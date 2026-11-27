package com.cole.barrier.trigger

import android.content.Context
import android.widget.Toast
import com.cole.barrier.data.BlockingRepository

/**
 * The kinds of trigger a tag or QR code can carry. This enum is the single
 * place that defines them: the URI, how it's described in the UI, and what it
 * does to the blocking state. Everything else (NFC, QR, tag writing, QR
 * generation) reads from here.
 *
 * NOTE: the manifest's NFC intent-filters must list every host used here.
 */
enum class TriggerAction(
    val uri: String,
    val title: String,
    val description: String,
) {
    TOGGLE(
        uri = "barrier://toggle",
        title = "Lock / Unlock",
        description = "Each scan flips the barrier: raises it if it's down, lowers it if it's up.",
    ),
    LOCK(
        uri = "barrier://lock",
        title = "Lock",
        description = "Always raises the barrier. Scanning it again changes nothing.",
    ),
    UNLOCK(
        uri = "barrier://unlock",
        title = "Unlock",
        description = "Always lowers the barrier. Pair it with a Lock tag somewhere else.",
    );

    /** Pure state transition: given whether blocking is on now, is it on afterwards? */
    fun nextState(currentlyBlocking: Boolean): Boolean = when (this) {
        TOGGLE -> !currentlyBlocking
        LOCK -> true
        UNLOCK -> false
    }
}

/** Result of checking a scanned payload. */
sealed interface ParseResult {
    data class Valid(val action: TriggerAction) : ParseResult
    data object NotBarrier : ParseResult
}

/**
 * Pure parsing (no Android classes, so it's unit-testable on the PC).
 * Matches case-insensitively and ignores any "?query" part, so codes with
 * extra parameters still work.
 */
object TriggerParser {
    fun parse(payload: String?): ParseResult {
        val base = payload?.trim()?.substringBefore('?') ?: return ParseResult.NotBarrier
        val action = TriggerAction.entries.firstOrNull { it.uri.equals(base, ignoreCase = true) }
        return if (action != null) ParseResult.Valid(action) else ParseResult.NotBarrier
    }
}

/**
 * The one place that turns a scan (NFC or QR) into a state change, so both
 * paths behave identically.
 */
class TriggerHandler(
    private val context: Context,
    private val repository: BlockingRepository,
) {

    /** Validates [payload] and, if it's a valid trigger, applies it. */
    suspend fun handle(payload: String?): ParseResult {
        val result = TriggerParser.parse(payload)
        if (result is ParseResult.Valid) apply(result.action)
        return result
    }

    /** Applies an action directly (also used by the debug "simulate scan" button). */
    suspend fun apply(action: TriggerAction) {
        val change = repository.updateBlocking(action::nextState)
        val message = when {
            change.before == change.after && change.after -> "Barrier is already up"
            change.before == change.after -> "Barrier is already down"
            change.after -> "Barrier is UP: apps blocked"
            else -> "Barrier is DOWN: apps unblocked"
        }
        toast(message)
    }

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    companion object {
        fun describe(result: ParseResult): String = when (result) {
            is ParseResult.Valid -> "OK"
            ParseResult.NotBarrier -> "That's not a Barrier code"
        }
    }
}
