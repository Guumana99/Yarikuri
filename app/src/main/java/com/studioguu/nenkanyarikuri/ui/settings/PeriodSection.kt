package com.studioguu.nenkanyarikuri.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.HolidayShift
import com.studioguu.nenkanyarikuri.domain.MonthNaming
import com.studioguu.nenkanyarikuri.domain.MonthPeriod
import com.studioguu.nenkanyarikuri.domain.MonthRule
import com.studioguu.nenkanyarikuri.ui.common.ChoiceField
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.RadioRow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun startDayText(day: Int): String =
    if (day == MonthRule.MONTH_END) stringResource(R.string.start_day_month_end)
    else stringResource(R.string.start_day_number, day)

@Composable
private fun shiftNote(shift: HolidayShift): String = stringResource(
    when (shift) {
        HolidayShift.NONE -> R.string.shift_none_note
        HolidayShift.PREVIOUS_BUSINESS_DAY -> R.string.shift_previous_note
        HolidayShift.NEXT_BUSINESS_DAY -> R.string.shift_next_note
    },
)

@Composable
private fun shiftText(shift: HolidayShift): String = stringResource(
    when (shift) {
        HolidayShift.NONE -> R.string.shift_none
        HolidayShift.PREVIOUS_BUSINESS_DAY -> R.string.shift_previous
        HolidayShift.NEXT_BUSINESS_DAY -> R.string.shift_next
    },
)

@Composable
private fun namingText(naming: MonthNaming): String = stringResource(
    when (naming) {
        MonthNaming.START_MONTH -> R.string.naming_start
        MonthNaming.END_MONTH -> R.string.naming_end
    },
)

/** The setting in one line, for the menu. */
@Composable
fun periodSummary(rule: MonthRule): String {
    val day = startDayText(rule.startDay)
    val shift = shiftText(rule.holidayShift)
    return if (rule.isCalendarMonth) stringResource(R.string.period_summary_calendar, day, shift)
    else stringResource(R.string.period_summary, day, shift, namingText(rule.naming))
}

/** Choosing how months are cut; also the first step of the first-run setup. */
@Composable
fun PeriodSection(rule: MonthRule, onChange: (MonthRule) -> Unit, today: LocalDate = LocalDate.now()) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val (month, range) = remember(rule, today) {
            val period = MonthPeriod(rule)
            val current = period.budgetMonthOf(today)
            current to period.periodOf(current)
        }
        val format = DateTimeFormatter.ofPattern("M/d")
        val example = stringResource(
            R.string.period_example,
            month.month,
            range.start.format(format),
            range.endInclusive.format(format),
        )
        Note(stringResource(R.string.period_note))
        Note(stringResource(R.string.period_note_example), Modifier.padding(bottom = 8.dp))
        StartDayRow(
            example = example,
            field = { modifier ->
                ChoiceField(
                    label = stringResource(R.string.start_day_label),
                    selected = rule.startDay,
                    choices = (MonthRule.MIN_START_DAY..MonthRule.MAX_NUMBERED_START_DAY) + MonthRule.MONTH_END,
                    text = { startDayText(it) },
                    onChoose = { onChange(rule.copy(startDay = it)) },
                    modifier = modifier,
                )
            },
        )
        Note(stringResource(R.string.start_day_note))
        Text(stringResource(R.string.shift_label), Modifier.padding(top = 12.dp))
        HolidayShift.entries.forEach { shift ->
            RadioRow(shiftText(shift), selected = rule.holidayShift == shift, description = shiftNote(shift)) {
                onChange(rule.copy(holidayShift = shift))
            }
        }
        Note(stringResource(R.string.shift_note))
        if (!rule.isCalendarMonth) {
            Text(stringResource(R.string.naming_label), Modifier.padding(top = 12.dp))
            MonthNaming.entries.forEach { naming ->
                RadioRow(namingText(naming), selected = rule.naming == naming) {
                    onChange(rule.copy(naming = naming))
                }
            }
        }
        Note(stringResource(R.string.period_change_note), Modifier.padding(top = 8.dp))
    }
}

private val START_FIELD_MIN_WIDTH = 120.dp
private val EXAMPLE_WIDTH = 132.dp
private val EXAMPLE_GAP = 12.dp

/**
 * The start-day choice with "this month is ..." on its right, in a place of its own width (two
 * lines, whatever the date), so that changing the choice moves nothing around it. Where the width
 * cannot hold both (a narrow device, large type) the text goes under the choice instead.
 */
@Composable
private fun StartDayRow(example: String, field: @Composable (Modifier) -> Unit) {
    val density = LocalDensity.current
    // The text grows with the type size, so does the place for it.
    val exampleWidth = EXAMPLE_WIDTH * density.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val sideBySide = maxWidth >= START_FIELD_MIN_WIDTH + EXAMPLE_GAP + exampleWidth
        if (sideBySide) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                field(Modifier.weight(1f))
                Text(
                    example,
                    style = MaterialTheme.typography.bodyMedium,
                    minLines = 2,
                    maxLines = 2,
                    modifier = Modifier.padding(start = EXAMPLE_GAP).width(exampleWidth),
                )
            }
        } else {
            Column {
                field(Modifier)
                Text(example, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
