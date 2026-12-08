package com.studioguu.nenkanyarikuri.ui.common

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import com.studioguu.nenkanyarikuri.R

/** After an item is added: where its monthly amounts go, with a button that opens the place. */
suspend fun SnackbarHostState.showPlanHint(context: Context, onEnterPlan: () -> Unit) {
    val result = showSnackbar(
        message = context.getString(R.string.plan_hint_after_add),
        actionLabel = context.getString(R.string.plan_hint_action),
        // With a button the default is to stay until pressed.
        duration = SnackbarDuration.Long,
    )
    if (result == SnackbarResult.ActionPerformed) onEnterPlan()
}
