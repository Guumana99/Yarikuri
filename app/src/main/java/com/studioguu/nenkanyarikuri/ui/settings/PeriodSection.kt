package com.studioguu.nenkanyarikuri.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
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
        ChoiceField(
            label = stringResource(R.string.start_day_label),
            selected = rule.startDay,
            choices = (MonthRule.MIN_START_DAY..MonthRule.MAX_NUMBERED_START_DAY) + MonthRule.MONTH_END,
            text = { startDayText(it) },
            onChoose = { onChange(rule.copy(startDay = it)) },
        )
        Note(stringResource(R.string.start_day_note))
        Text(stringResource(R.string.shift_label), Modifier.padding(top = 12.dp))
        HolidayShift.entries.forEach { shift ->
            RadioRow(shiftText(shift), selected = rule.holidayShift == shift) {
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
        val (month, range) = remember(rule, today) {
            val period = MonthPeriod(rule)
            val current = period.budgetMonthOf(today)
            current to period.periodOf(current)
        }
        val format = DateTimeFormatter.ofPattern("M/d")
        Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Text(
                stringResource(
                    R.string.period_example,
                    month.month,
                    range.start.format(format),
                    range.endInclusive.format(format),
                ),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
        Note(stringResource(R.string.period_change_note), Modifier.padding(top = 8.dp))
    }
}
