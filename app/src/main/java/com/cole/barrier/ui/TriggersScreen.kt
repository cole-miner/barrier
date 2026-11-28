package com.cole.barrier.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.cole.barrier.trigger.PrintSize
import com.cole.barrier.trigger.QrCodes
import com.cole.barrier.trigger.QrPrinter
import com.cole.barrier.trigger.TriggerAction
import kotlinx.coroutines.launch

/** One card per trigger type, each with its QR code and ways to get it onto a tag or paper. */
@Composable
fun TriggersScreen(onWriteTag: (TriggerAction) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val hasNfc = remember { nfcState(context) != NfcState.UNAVAILABLE }
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onClose)

    // The codes whose "Print" was tapped (null = size dialog closed).
    var printing by remember { mutableStateOf<List<TriggerAction>?>(null) }
    printing?.let { actions ->
        PrintSizeDialog(
            what = actions.joinToString(" + ") { it.title },
            onDismiss = { printing = null },
            onPrint = { size ->
                printing = null
                QrPrinter.print(context, actions, size)
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        ScreenHeader("Triggers", onBack = onClose)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(TriggerAction.entries) { action ->
                TriggerCard(
                    action = action,
                    hasNfc = hasNfc,
                    onWriteTag = { onWriteTag(action) },
                    onShare = { scope.launch { QrCodes.share(context, action) } },
                    onPrint = { printing = listOf(action) },
                )
            }
            item {
                OutlinedButton(
                    onClick = { printing = listOf(TriggerAction.LOCK, TriggerAction.UNLOCK) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Print Lock + Unlock together") }
            }
        }
    }
}

@Composable
private fun TriggerCard(
    action: TriggerAction,
    hasNfc: Boolean,
    onWriteTag: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
) {
    val qr = remember(action) { QrCodes.qrBitmap(action.uri, 512).asImageBitmap() }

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
            // FlowRow wraps onto a second line on narrow screens.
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

@Composable
private fun PrintSizeDialog(what: String, onDismiss: () -> Unit, onPrint: (PrintSize) -> Unit) {
    var selected by remember { mutableStateOf(PrintSize.MEDIUM) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Print $what") },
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
