package com.studioguu.nenkanyarikuri.ui.data

import com.studioguu.nenkanyarikuri.domain.CategoryType
import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studioguu.nenkanyarikuri.BuildConfig
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.data.transfer.DataTransferRepository
import com.studioguu.nenkanyarikuri.data.transfer.ExportFiles
import com.studioguu.nenkanyarikuri.domain.MonthPeriod
import com.studioguu.nenkanyarikuri.domain.MonthRule
import com.studioguu.nenkanyarikuri.domain.csv.AllData
import com.studioguu.nenkanyarikuri.domain.csv.CsvError
import com.studioguu.nenkanyarikuri.domain.csv.CsvForm
import com.studioguu.nenkanyarikuri.domain.csv.CsvRead
import com.studioguu.nenkanyarikuri.domain.csv.CsvReader
import com.studioguu.nenkanyarikuri.domain.csv.CsvText
import com.studioguu.nenkanyarikuri.domain.csv.CsvWriter
import com.studioguu.nenkanyarikuri.domain.csv.FileInfo
import com.studioguu.nenkanyarikuri.domain.csv.TablePlan
import com.studioguu.nenkanyarikuri.domain.csv.csvFileName
import com.studioguu.nenkanyarikuri.domain.csv.planTable
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What is to be written out; [year] matters to the table form only. */
data class ExportRequest(val form: CsvForm, val year: Int)

/** The years the table form can be written for, and the one offered first (null: there are none). */
data class ExportYears(val years: List<Int>, val initial: Int?) {
    companion object {
        /** This year if it has amounts, else the last one before it that has, else the first after. */
        fun of(years: List<Int>, thisYear: Int) =
            ExportYears(years, years.lastOrNull { it <= thisYear } ?: years.firstOrNull())
    }
}

/** A file that has been read, as the preview shows it before anything is changed. */
data class ImportSession(
    val read: CsvRead,
    /** The data as it was when the file was read. */
    val current: AllData,
    /** The year a table is added to. */
    val year: Int,
    /** The types chosen for categories a table makes. */
    val chosenTypes: Map<String, CategoryType> = emptyMap(),
) {
    /** What a category the table makes will be: as chosen, or else as its name suggests. */
    fun typeOf(category: String): CategoryType = chosenTypes[category] ?: CategoryType.ofOutflowName(category)

    /** Only a table made by hand leaves its year open: what the app writes says it. */
    val canChooseYear: Boolean = (read as? CsvRead.Table)?.file?.let { it.year == null } == true

    val tablePlan: TablePlan? = (read as? CsvRead.Table)?.let { planTable(it.file, current, year) }

    val errors: List<CsvError> = read.errors + tablePlan?.errors.orEmpty()

    val canImport: Boolean =
        errors.isEmpty() && read !is CsvRead.Unreadable && tablePlan?.isEmpty != true
}

sealed interface DataEvent {
    /** Said in passing: it went well. */
    data class Done(@param:StringRes val message: Int) : DataEvent

    /** Said until dismissed: it did not, and why. */
    data class Failed(@param:StringRes val message: Int) : DataEvent

    data class Share(val file: File) : DataEvent

    /** A file has been read: [session] holds it. */
    data object ShowPreview : DataEvent

    data object Imported : DataEvent
}

/** CSV export and import, and undoing an import. */
@HiltViewModel
class DataViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val transfer: DataTransferRepository,
    private val exportFiles: ExportFiles,
) : ViewModel() {
    private val events = Channel<DataEvent>(Channel.BUFFERED)
    val eventFlow: Flow<DataEvent> = events.receiveAsFlow()

    private val mutableExportYears = MutableStateFlow<ExportYears?>(null)
    val exportYears: StateFlow<ExportYears?> = mutableExportYears.asStateFlow()

    private val mutableSession = MutableStateFlow<ImportSession?>(null)
    val session: StateFlow<ImportSession?> = mutableSession.asStateFlow()

    private val mutableBusy = MutableStateFlow(false)

    /** While something is being read or written; nothing else is started then. */
    val busy: StateFlow<Boolean> = mutableBusy.asStateFlow()

    fun prepareExport() {
        mutableExportYears.value = null
        work(R.string.export_failed_read) {
            val data = transfer.snapshot()
            mutableExportYears.value = ExportYears.of(CsvWriter.tableYears(data), thisYear(data))
        }
    }

    fun fileName(request: ExportRequest): String = csvFileName(request.form, request.year, LocalDate.now())

    /** Writes into the file the user has just made with the system's picker. */
    fun save(request: ExportRequest, uri: Uri) = work(R.string.export_failed_read) {
        val bytes = bytesOf(request)
        writing {
            withContext(Dispatchers.IO) {
                val stream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: throw FileNotFoundException(uri.toString())
                stream.use { it.write(bytes) }
            }
            events.send(DataEvent.Done(R.string.export_done))
        }
    }

    fun share(request: ExportRequest) = work(R.string.export_failed_read) {
        val bytes = bytesOf(request)
        writing {
            val file = withContext(Dispatchers.IO) { exportFiles.write(fileName(request), bytes) }
            // Whether it was sent is not known: nothing is said about it being done.
            events.send(DataEvent.Share(file))
        }
    }

    /** Reads the file picked and shows what taking it in would do. */
    fun open(uri: Uri) = work(R.string.import_failed_open) {
        val read = withContext(Dispatchers.IO) {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw FileNotFoundException(uri.toString())
            // One byte over the limit is enough for the reader to refuse the file.
            CsvReader.read(stream.use { readUpTo(it, CsvText.MAX_BYTES + 1) })
        }
        val current = transfer.snapshot()
        val year = (read as? CsvRead.Table)?.file?.year ?: thisYear(current)
        mutableSession.value = ImportSession(read, current, year)
        events.send(DataEvent.ShowPreview)
    }

    /** For a table that does not say its year; one that does goes into that year. */
    fun chooseYear(year: Int) {
        val session = mutableSession.value?.takeIf { it.canChooseYear } ?: return
        mutableSession.value = session.copy(year = year)
    }

    fun chooseType(category: String, type: CategoryType) {
        val session = mutableSession.value ?: return
        mutableSession.value = session.copy(chosenTypes = session.chosenTypes + (category to type))
    }

    /** Takes in the file of the preview. */
    fun import() {
        val session = mutableSession.value?.takeIf { it.canImport } ?: return
        work(R.string.import_failed) {
            when (val read = session.read) {
                is CsvRead.Table ->
                    transfer.addTable(read.file, session.year, session.chosenTypes, info())
                is CsvRead.Everything -> transfer.replaceAll(read.data, info())
                is CsvRead.Unreadable -> return@work
            }
            events.send(DataEvent.Done(R.string.import_done))
            events.send(DataEvent.Imported)
        }
    }

    fun restore() = work(R.string.restore_failed) {
        transfer.restore()
        events.send(DataEvent.Done(R.string.restore_done))
    }

    private suspend fun bytesOf(request: ExportRequest): ByteArray {
        val data = transfer.snapshot()
        return when (request.form) {
            CsvForm.TABLE -> CsvWriter.table(data, request.year, info())
            CsvForm.ALL -> CsvWriter.all(data, info())
        }
    }

    /** A failure while putting the file where it goes has reasons of its own. */
    private suspend fun writing(action: suspend () -> Unit) {
        try {
            action()
        } catch (e: FileNotFoundException) {
            events.send(DataEvent.Failed(R.string.export_failed_open))
        } catch (e: SecurityException) {
            events.send(DataEvent.Failed(R.string.export_failed_open))
        } catch (e: IOException) {
            events.send(DataEvent.Failed(R.string.export_failed_write))
        }
    }

    private fun work(@StringRes failure: Int, action: suspend () -> Unit) {
        if (mutableBusy.value) return
        mutableBusy.value = true
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                events.send(DataEvent.Failed(failure))
            } finally {
                mutableBusy.value = false
            }
        }
    }

    private fun info() = FileInfo(BuildConfig.VERSION_NAME, LocalDateTime.now())

    /** The year of the budget month today lies in. */
    private fun thisYear(data: AllData): Int {
        val rule = MonthRule(data.settings.startDay, data.settings.holidayShift, data.settings.naming)
        return MonthPeriod(rule).budgetMonthOf(LocalDate.now()).year
    }

    private fun readUpTo(stream: InputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (out.size() < limit) {
            val count = stream.read(buffer, 0, minOf(buffer.size, limit - out.size()))
            if (count < 0) break
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }
}
