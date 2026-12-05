package com.studioguu.nenkanyarikuri.ui.common

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, previousLabel)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            if (note != null) Note(note)
        }
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, nextLabel)
        }
    }
}

/** "○月分" with its year and days, between the arrows. */
@Composable
fun MonthStepper(period: MonthPeriod, month: BudgetMonth, onPrevious: () -> Unit, onNext: () -> Unit) {
    val days = period.periodOf(month)
    val format = DateTimeFormatter.ofPattern("M/d")
    Stepper(
        title = stringResource(R.string.home_month, month.month),
        note = stringResource(R.string.home_period, month.year, days.start.format(format), days.endInclusive.format(format)),
        previousLabel = stringResource(R.string.home_previous),
        nextLabel = stringResource(R.string.home_next),
        onPrevious = onPrevious,
        onNext = onNext,
    )
}
