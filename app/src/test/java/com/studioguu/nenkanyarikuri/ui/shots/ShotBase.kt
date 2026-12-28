package com.studioguu.nenkanyarikuri.ui.shots

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.studioguu.nenkanyarikuri.data.AmountRepository
import com.studioguu.nenkanyarikuri.data.RegistryRepository
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.ui.AppRoot
import com.studioguu.nenkanyarikuri.ui.AppViewModel
import com.studioguu.nenkanyarikuri.ui.TestData
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerViewModel
import com.studioguu.nenkanyarikuri.ui.ledger.LocalToday
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import java.io.File
import java.time.LocalDate
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * What the two shooting tests share: the app in the dark theme on 2026-12-10, a phone of 411 x 891 dp
 * at xxhdpi (1233 x 2673 px), and the sample of [ShotSample]. Pictures are written only when asked for
 * (`./gradlew recordRoborazziDebug ...`, docs/デザイン.md); an ordinary test run builds the screens and
 * writes nothing, so it never fails on a changed picture.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
abstract class ShotBase {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    protected val context: Context = ApplicationProvider.getApplicationContext()
    protected val db: AppDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .addCallback(InitialData(context))
        .allowMainThreadQueries()
        .build()
    protected val settings = SettingsRepository(db)
    protected val registry = RegistryRepository(db)
    protected val amounts = AmountRepository(db)
    protected val testData by lazy { TestData(context, db) }

    protected val today: LocalDate = LocalDate.of(ShotSample.YEAR, 12, 10)

    /** The one show() made, for a test to ask it as MainActivity does. */
    protected lateinit var appViewModel: AppViewModel

    protected fun sample() = ShotSample.build(db, settings, registry, amounts)

    protected fun show() {
        // The test activity has a title bar of its own, drawn over the top of the screen; it is no part of the app.
        compose.runOnUiThread { compose.activity.actionBar?.hide() }
        val app = AppViewModel(settings)
        appViewModel = app
        val settingsViewModel = SettingsViewModel(settings, registry, testData.backups)
        val ledger = LedgerViewModel(settings, registry, amounts)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalToday provides today,
                LocalDensity provides Density(density.density, 1f),
            ) {
                YarikuriTheme(dark = true) { AppRoot(app, settingsViewModel, ledger, testData.viewModel) }
            }
        }
    }

    protected fun waitFor(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    protected fun waitGone(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isEmpty()
    }

    /**
     * For a screen with a text field in focus, whose blinking cursor keeps Compose from ever being
     * idle: the clock is stopped and moved by hand, and nothing waits for idle.
     */
    protected fun freezeClock() {
        compose.mainClock.autoAdvance = false
    }

    protected fun waitForFrozen(text: String) {
        repeat(50) {
            if (compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()) return
            compose.mainClock.advanceTimeBy(100)
        }
        error("no node with text $text")
    }

    protected fun text(text: String, index: Int = 0): SemanticsNodeInteraction {
        waitFor(text)
        return compose.onAllNodesWithText(text, substring = true)[index]
    }

    protected fun tab(name: String) {
        compose.onAllNodesWithText(name).onFirst().performClick()
    }

    /** The whole screen, dialogs too, to [file] (a .png), once the screen is still. */
    protected fun capture(file: File) {
        if (compose.mainClock.autoAdvance) compose.waitForIdle() else compose.mainClock.advanceTimeBy(200)
        file.parentFile?.mkdirs()
        captureScreenRoboImage(file.path)
    }

    /** The place of a node on the screen, in pixels. */
    protected fun boundsOf(node: SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().boundsInWindow

    /** Where the pictures of one kind go: app/build/shots/<kind>/. */
    protected fun shotsDir(kind: String) = File(BUILD_SHOTS, kind)

    /**
     * Takes the screen to <dir>/<name>.png and writes <name>.json beside it: the size of the picture
     * and, for each anchor, where it is on the screen (left, top, right, bottom in px). tools/make_guide.py
     * puts the circles and arrows of tools/guide_marks.json on it by those anchors.
     *
     * @param inDialog the anchors are in a dialog, whose positions count from its own window, which sits
     *   in the middle of the screen.
     */
    protected fun record(
        dir: File,
        name: String,
        inDialog: Boolean = false,
        anchors: Map<String, () -> SemanticsNodeInteraction> = emptyMap(),
    ) {
        val places = LinkedHashMap<String, List<Int>>()
        if (compose.mainClock.autoAdvance) compose.waitForIdle()
        val width = context.resources.displayMetrics.widthPixels
        val height = context.resources.displayMetrics.heightPixels
        var dx = 0f
        var dy = 0f
        if (inDialog) {
            // The dialog's own box is the top of the tree that the first anchor sits in.
            var top = anchors.values.first()().fetchSemanticsNode()
            while (top.parent != null) top = top.parent!!
            val box = top.boundsInWindow
            dx = (width - box.width) / 2f
            dy = (height - box.height) / 2f
        }
        anchors.forEach { (key, find) ->
            val box = boundsOf(find())
            places[key] = listOf(box.left + dx, box.top + dy, box.right + dx, box.bottom + dy).map { it.toInt() }
        }
        capture(File(dir, "$name.png"))
        File(dir, "$name.json").writeText(
            buildString {
                append("{\"width\":$width,\"height\":$height,\"actionBar\":$ACTION_BAR_PX,\"anchors\":{")
                append(places.entries.joinToString(",") { (k, v) -> "\"$k\":${v.joinToString(",", "[", "]")}" })
                append("}}\n")
            },
        )
    }

    companion object {
        /** Nothing is cut off the top of a screen (the test activity's title bar is hidden); the tools still read it. */
        const val ACTION_BAR_PX = 0

        /** Unit tests run in app/. */
        val BUILD_SHOTS = File("build/shots")
    }
}
