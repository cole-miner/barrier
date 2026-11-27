package com.cole.barrier.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.nfc.NfcAdapter
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.cole.barrier.BuildConfig
import com.cole.barrier.blocker.BlockerService

/** The main screen: current status plus a setup checklist. */
@Composable
fun HomeScreen(
    isBlocking: Boolean,
    blockedCount: Int,
    onScanQr: () -> Unit,
    onOpenTriggers: () -> Unit,
    onChooseApps: () -> Unit,
    onSimulateScan: () -> Unit,
) {
    val context = LocalContext.current

    // These live in system Settings, which can change while we're in the
    // background, so re-check every time the screen resumes.
    var serviceEnabled by remember { mutableStateOf(false) }
    var nfcState by remember { mutableStateOf(NfcState.UNAVAILABLE) }
    LifecycleResumeEffect(Unit) {
        serviceEnabled = isBlockerServiceEnabled(context)
        nfcState = nfcState(context)
        onPauseOrDispose { }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Barrier", style = MaterialTheme.typography.displaySmall)

        // --- Big status card ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (isBlocking) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.secondaryContainer
            ),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (isBlocking) "Barrier is UP" else "Barrier is DOWN",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    if (isBlocking) "$blockedCount app(s) blocked. Scan your tag to lower it."
                    else "Nothing blocked. Scan your tag to raise it.",
                )
            }
        }

        // --- Step 1: accessibility service ---
        SetupCard(
            title = if (serviceEnabled) "✓ Blocker service enabled" else "1. Enable the blocker service",
            done = serviceEnabled,
        ) {
            if (!serviceEnabled) {
                // Google Play requires a clear, in-app disclosure BEFORE sending the
                // user to enable an accessibility service used for non-accessibility purposes.
                Text(
                    "Barrier uses Android's Accessibility API only to detect which app is " +
                        "opening, so it can block apps you've chosen while the barrier is up. " +
                        "It does not read screen content or collect any data."
                )
                Button(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }) { Text("Open Accessibility settings") }
            }
        }

        // --- Step 2: choose apps ---
        SetupCard(
            title = if (blockedCount > 0) "✓ $blockedCount app(s) selected" else "2. Choose apps to block",
            done = blockedCount > 0,
        ) {
            OutlinedButton(onClick = onChooseApps) { Text("Choose apps") }
        }

        // --- Step 3: trigger ---
        SetupCard(title = "3. Set up your triggers", done = true) {
            Text("Make NFC tags or printable QR codes: one Lock / Unlock tag, or a separate Lock and Unlock pair.")
            Button(onClick = onOpenTriggers) { Text("Tags & QR codes") }
            Text(
                when (nfcState) {
                    NfcState.ENABLED -> "NFC: ready"
                    NfcState.DISABLED -> "NFC: turned off in Settings"
                    NfcState.UNAVAILABLE -> "NFC: not available on this device (use QR)"
                },
                style = MaterialTheme.typography.bodySmall,
            )
            if (nfcState == NfcState.DISABLED) {
                OutlinedButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { Text("Turn on NFC") }
            }
            OutlinedButton(onClick = onScanQr) { Text("Scan QR code") }
        }

        // --- Debug-only tools (hidden in release builds) ---
        if (BuildConfig.DEBUG) {
            OutlinedButton(onClick = onSimulateScan) { Text("Debug: simulate a scan") }
        }
    }
}

@Composable
private fun SetupCard(title: String, done: Boolean, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

private enum class NfcState { ENABLED, DISABLED, UNAVAILABLE }

private fun nfcState(context: Context): NfcState {
    val adapter = NfcAdapter.getDefaultAdapter(context) ?: return NfcState.UNAVAILABLE
    return if (adapter.isEnabled) NfcState.ENABLED else NfcState.DISABLED
}

/**
 * Android has no direct "is my accessibility service on?" API for apps, so we
 * read the system setting that lists enabled services ("pkg/class:pkg/class:...").
 */
private fun isBlockerServiceEnabled(context: Context): Boolean {
    val ours = ComponentName(context, BlockerService::class.java)
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    return enabled.split(':').any { ComponentName.unflattenFromString(it) == ours }
}
