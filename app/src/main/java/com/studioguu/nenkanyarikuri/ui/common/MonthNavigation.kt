package com.studioguu.nenkanyarikuri.ui.common

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.studioguu.nenkanyarikuri.ui.theme.AppTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.MonthPeriod
import com.studioguu.nenkanyarikuri.domain.csv.CSV_YEARS
import java.time.format.DateTimeFormatter

private val SWIPE_DISTANCE = 64.dp

/** Swiping across moves on: pulled to the left, the next one comes in. */
@Composable
fun Modifier.swipeToMove(onPrevious: () -> Unit, onNext: () -> Unit): Modifier {
    val previous by rememberUpdatedState(onPrevious)
    val next by rememberUpdatedState(onNext)
    return pointerInput(Unit) {
        var dragged = 0f
        detectHorizontalDragGestures(
            onDragStart = { dragged = 0f },
            onDragEnd = {
                if (dragged < -SWIPE_DISTANCE.toPx()) next()
                else if (dragged > SWIPE_DISTANCE.toPx()) previous()
            },
        ) { change, amount ->
            change.consume()
            dragged += amount
        }
    }
}

/** A title between the arrows to the one before and the one after. */
@Composable
fun Stepper(
    title: String,
    note: String?,
    previousLabel: String,
    nextLabel: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    canPrevious: Boolean = true,
    canNext: Boolean = true,
) {
    val colors = AppTheme.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious, enabled = canPrevious) {
            Icon(
                ImageVector.vectorResource(R.drawable.ic_chevron_left),
                previousLabel,
                tint = if (canPrevious) colors.textSub else colors.textNone,
            )
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = colors.text)
            if (note != null) Text(note, style = AppTheme.text.figureNote)
        }
        IconButton(onClick = onNext, enabled = canNext) {
            Icon(
                ImageVector.vectorResource(R.drawable.ic_chevron_right),
                nextLabel,
                tint = if (canNext) colors.textSub else colors.textNone,
            )
        }
    }
}

/** "○月分" with its year and days, between the arrows. */
@Composable
fun MonthStepper(
    period: MonthPeriod,
    month: BudgetMonth,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    canPrevious: Boolean = month.canMove(-1),
    canNext: Boolean = month.canMove(1),
) {
    val days = period.periodOf(month)
    val format = DateTimeFormatter.ofPattern("M/d")
    Stepper(
        title = stringResource(R.string.home_month, month.month),
        note = stringResource(R.string.home_period, month.year, days.start.format(format), days.endInclusive.format(format)),
        previousLabel = stringResource(R.string.home_previous),
        nextLabel = stringResource(R.string.home_next),
        onPrevious = onPrevious,
        onNext = onNext,
        canPrevious = canPrevious,
        canNext = canNext,
    )
}

/** The years the screens can move across: the ones a CSV can hold. */
val MOVABLE_YEARS: IntRange get() = CSV_YEARS

/** Whether the month [by] months away is still in a year that can be moved to. */
fun BudgetMonth.canMove(by: Int): Boolean = plusMonths(by.toLong()).year in MOVABLE_YEARS
