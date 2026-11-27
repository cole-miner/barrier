package com.cole.barrier.ui

import android.nfc.NfcAdapter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cole.barrier.trigger.PrintSize
import com.cole.barrier.trigger.QrCodes
import com.cole.barrier.trigger.QrPrinter
import com.cole.barrier.trigger.TriggerAction
import kotlinx.coroutines.launch

/**
 * One card per trigger type (Lock/Unlock, Lock, Unlock), each with its QR code
 * and ways to put it on a tag or get the QR off the phone.
 */
@Composable
fun TriggersScreen(onWriteTag: (TriggerAction) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val hasNfc = remember { NfcAdapter.getDefaultAdapter(context) != null }
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onClose)

    // Which trigger's "Print" was tapped (null = size dialog closed).
    var printing by remember { mutableStateOf<TriggerAction?>(null) }
    printing?.let { action ->
        PrintSizeDialog(
            action = action,
            onDismiss = { printing = null },
            onPrint = { size ->
                printing = null
                QrPrinter.print(context, action, size)
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClose) { Text("Back") }
            Text("Triggers", style = MaterialTheme.typography.titleLarge)
        }
        HorizontalDivider()

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    "Use one Lock / Unlock tag, or a separate Lock and Unlock pair " +
                        "(e.g. Lock by your desk, Unlock by the front door). " +
                        "Any of them can be an NFC tag or a printed QR code.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            items(TriggerAction.entries) { action ->
                val payload = action.uri
                TriggerCard(
                    action = action,
                    payload = payload,
                    hasNfc = hasNfc,
                    onWriteTag = { onWriteTag(action) },
                    onShare = { scope.launch { QrCodes.share(context, action) } },
                    onPrint = { printing = action },
                )
            }
        }
    }
}

/** Lets the user pick the printed size before opening the system print dialog. */
@Composable
private fun PrintSizeDialog(action: TriggerAction, onDismiss: () -> Unit, onPrint: (PrintSize) -> Unit) {
    var selected by remember { mutableStateOf(PrintSize.MEDIUM) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Print ${action.title} code") },
        text = {
            Column {
                Text(
                    "Prints at this exact size on any paper. 3 cm suits a sticker; " +
                        "bigger is easier to scan from a distance.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                PrintSize.entries.forEach { size ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = size }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected == size, onClick = { selected = size })
                        Text(size.label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPrint(selected) }) { Text("Print") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TriggerCard(
    action: TriggerAction,
    payload: String,
    hasNfc: Boolean,
    onWriteTag: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
) {
    // Generating a QR is quick, but remember() avoids redoing it on every recomposition.
    val qr = remember(payload) { QrCodes.qrBitmap(payload, 512).asImageBitmap() }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(action.title, style = MaterialTheme.typography.titleLarge)
            Text(action.description, style = MaterialTheme.typography.bodyMedium)
            Image(
                bitmap = qr,
                contentDescription = "QR code for ${action.title}",
                modifier = Modifier.size(180.dp).align(Alignment.CenterHorizontally),
            )
            Text(
                action.uri,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            // FlowRow wraps the buttons onto a second line on narrow screens.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (hasNfc) Button(onClick = onWriteTag) { Text("Write to NFC tag") }
                OutlinedButton(onClick = onShare) { Text("Share") }
                OutlinedButton(onClick = onPrint) { Text("Print") }
            }
        }
    }
}
