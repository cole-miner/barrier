package com.cole.barrier.trigger

import android.app.Activity
import android.content.Intent
import android.nfc.NfcAdapter
import android.os.Bundle
import com.cole.barrier.BarrierApp
import kotlinx.coroutines.launch

/**
 * Invisible entry point for triggers coming from outside the app:
 *  - NFC: Android's tag dispatch system launches us (action NDEF_DISCOVERED)
 *    when the unlocked phone touches a tag containing a Barrier URI.
 *  - Links: any app "opening" a barrier:// link launches us (action VIEW), e.g.
 *    the phone's normal camera app after scanning a Barrier QR code.
 * The manifest's intent-filters are what make Android pick us for both.
 *
 * Uses Theme.NoDisplay, so it never draws anything: it hands the URI to the
 * TriggerHandler and finishes immediately. NoDisplay activities MUST call
 * finish() before onCreate returns, or Android crashes them. The actual check
 * runs on the app-wide scope, so it completes even though we're already gone.
 */
class TriggerActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        finish()
    }

    private fun handleIntent(intent: Intent?) {
        val action = intent?.action
        if (action != NfcAdapter.ACTION_NDEF_DISCOVERED && action != Intent.ACTION_VIEW) return

        // Both paths deliver the barrier:// URI in intent.data (for NFC, Android
        // extracts it from the tag's first NDEF record for us).
        val payload = intent.data?.toString()
        val app = application as BarrierApp
        app.appScope.launch {
            val result = app.triggers.handle(payload)
            if (result !is ParseResult.Valid) app.triggers.toast(TriggerHandler.describe(result))
        }
    }
}
