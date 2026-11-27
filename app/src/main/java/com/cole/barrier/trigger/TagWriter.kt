package com.cole.barrier.trigger

import android.nfc.FormatException
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import java.io.IOException

/**
 * Writes the Barrier trigger onto a physical NFC tag.
 *
 * NFC tags store data in a standard format called NDEF (NFC Data Exchange
 * Format): a "message" made of one or more "records". We write two records:
 *
 *  1. A URI record containing `barrier://toggle`. This is what Android's tag
 *     dispatch system matches against TriggerActivity's intent-filter.
 *  2. An Android Application Record (AAR) naming our package. If Barrier is
 *     installed, the scan is guaranteed to go to us (no other app can claim it);
 *     if it isn't, Android opens Barrier's Play Store page instead.
 *
 * Record order matters: Android uses the FIRST record to build the intent,
 * so the URI must come before the AAR.
 */
object TagWriter {

    sealed interface Result {
        data object Success : Result
        data class Failure(val reason: String) : Result
    }

    fun buildMessage(packageName: String, payload: String): NdefMessage = NdefMessage(
        arrayOf(
            NdefRecord.createUri(payload),
            NdefRecord.createApplicationRecord(packageName),
        )
    )

    /**
     * Blocking I/O: talks to the tag over radio, so call it off the main thread
     * (NFC reader-mode callbacks already run on a background thread).
     */
    fun write(tag: Tag, message: NdefMessage): Result = try {
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            // Tag is already NDEF-formatted (most stickers you buy are).
            ndef.use {
                it.connect()
                when {
                    !it.isWritable -> Result.Failure("This tag is locked (read-only).")
                    it.maxSize < message.byteArrayLength -> Result.Failure(
                        "This tag is too small (${it.maxSize} bytes, need ${message.byteArrayLength})."
                    )
                    else -> {
                        it.writeNdefMessage(message)
                        Result.Success
                    }
                }
            }
        } else {
            // A factory-blank tag that supports NDEF but hasn't been formatted yet.
            val formatable = NdefFormatable.get(tag)
                ?: return Result.Failure("This kind of tag can't store Barrier data. Try an NTAG213/215 sticker.")
            formatable.use {
                it.connect()
                it.format(message)
            }
            Result.Success
        }
    } catch (_: IOException) {
        // Includes TagLostException: the tag moved out of range mid-write.
        Result.Failure("Lost contact with the tag. Hold it still against the phone and try again.")
    } catch (_: FormatException) {
        Result.Failure("The tag rejected the data. Try a different tag.")
    }
}
