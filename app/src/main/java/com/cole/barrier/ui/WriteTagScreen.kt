package com.cole.barrier.ui

import android.content.Intent
import android.nfc.NfcAdapter
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.cole.barrier.trigger.TagWriter
import com.cole.barrier.trigger.TriggerAction

private sealed interface WriteState {
    data object NoNfc : WriteState
    data object NfcOff : WriteState
    data object Waiting : WriteState
    data object Success : WriteState
    data class Error(val message: String) : WriteState
}

/**
 * "Hold a tag to your phone" screen that writes the Barrier trigger onto it.
 *
 * While this screen is showing, we turn on NFC *reader mode*: our app gets
 * exclusive access to any tag that comes near, and Android's normal tag
 * dispatch (which would launch TriggerActivity and toggle blocking) is
 * suppressed. Reader mode must only be on while we're in the foreground.
 */
@Composable
fun WriteTagScreen(action: TriggerAction, onClose: () -> Unit) {
    val activity = LocalActivity.current ?: return
    BackHandler(onBack = onClose)

    val message = remember(action) { TagWriter.buildMessage(activity.packageName, action.uri) }
    var state by remember { mutableStateOf<WriteState>(WriteState.Waiting) }

    LifecycleResumeEffect(Unit) {
        val adapter = NfcAdapter.getDefaultAdapter(activity)
        when {
            adapter == null -> state = WriteState.NoNfc
            !adapter.isEnabled -> state = WriteState.NfcOff
            else -> {
                if (state == WriteState.NoNfc || state == WriteState.NfcOff) state = WriteState.Waiting
                adapter.enableReaderMode(
                    activity,
                    { tag ->
                        // Runs on a background (binder) thread: fine for the
                        // blocking write, but UI state must be updated on the main thread.
                        val result = TagWriter.write(tag, message)
                        activity.runOnUiThread {
                            state = when (result) {
                                TagWriter.Result.Success -> WriteState.Success
                                is TagWriter.Result.Failure -> WriteState.Error(result.reason)
                            }
                        }
                    },
                    // Listen for every common NFC tag technology.
                    NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
                        NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V,
                    null,
                )
            }
        }
        onPauseOrDispose { adapter?.disableReaderMode(activity) }
    }

    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (val s = state) {
            WriteState.NoNfc -> {
                Title("No NFC on this device")
                Body("This phone (or emulator) can't write NFC tags. You can still use a QR code.")
            }

            WriteState.NfcOff -> {
                Title("NFC is turned off")
                Body("Turn on NFC, then come back to this screen.")
                Button(onClick = {
                    activity.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                }) { Text("Open NFC settings") }
            }

            WriteState.Waiting -> {
                CircularProgressIndicator()
                Title("Hold a tag to your phone")
                Text("Writing a ${action.title} tag", style = MaterialTheme.typography.titleMedium)
                Body(
                    "Touch an NFC sticker or card to the back of your phone and hold it still " +
                        "for a second. NTAG213 / NTAG215 stickers work well. Anything already on the tag will be replaced."
                )
            }

            WriteState.Success -> {
                Title("✓ ${action.title} tag ready")
                Body(
                    "Tap this tag with your phone (unlocked) any time. " + action.description
                )
                OutlinedButton(onClick = { state = WriteState.Waiting }) { Text("Write another tag") }
            }

            is WriteState.Error -> {
                Title("Couldn't write that tag")
                Body(s.message)
                OutlinedButton(onClick = { state = WriteState.Waiting }) { Text("Try again") }
            }
        }

        Button(onClick = onClose) { Text("Done") }
    }
}

@Composable
private fun Title(text: String) =
    Text(text, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)

@Composable
private fun Body(text: String) =
    Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
