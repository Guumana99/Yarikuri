package com.studioguu.nenkanyarikuri.ui.support

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.ui.common.SettingRow

/** The open-source libraries by name; one tapped shows its licence. */
@Composable
fun LicensesScreen() {
    val context = LocalContext.current
    val libraries = remember { OssLicenses.load(context) }
    var shown by rememberSaveable { mutableStateOf<String?>(null) }

    if (libraries.isEmpty()) {
        Text(stringResource(R.string.licenses_empty), Modifier.padding(16.dp))
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(libraries, key = { it.name }) { library ->
            SettingRow(title = library.name, onClick = { shown = library.name })
        }
    }
    libraries.firstOrNull { it.name == shown }?.let { library ->
        AlertDialog(
            onDismissRequest = { shown = null },
            title = { Text(library.name) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(library.text, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { shown = null }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }
}
