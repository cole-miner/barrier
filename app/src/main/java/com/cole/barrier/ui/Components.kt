package com.cole.barrier.ui

import android.content.Context
import android.content.Intent
import android.nfc.NfcAdapter
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** "Back  Title" bar with a divider underneath, shared by the sub-screens. */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onBack) { Text("Back") }
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
    HorizontalDivider()
}

enum class NfcState { ENABLED, DISABLED, UNAVAILABLE }

fun nfcState(context: Context): NfcState {
    val adapter = NfcAdapter.getDefaultAdapter(context) ?: return NfcState.UNAVAILABLE
    return if (adapter.isEnabled) NfcState.ENABLED else NfcState.DISABLED
}

/** Opens a system Settings page, e.g. [android.provider.Settings.ACTION_NFC_SETTINGS]. */
fun Context.openSettings(action: String) =
    startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
