package com.cole.barrier.trigger

/**
 * The kinds of trigger a tag or QR code can carry: the URI, how it's described
 * in the UI, and what it does to the blocking state.
 *
 * NOTE: AndroidManifest.xml has an intent-filter per host; keep them in sync.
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

    /** Given whether blocking is on now, is it on afterwards? */
    fun nextState(currentlyBlocking: Boolean): Boolean = when (this) {
        TOGGLE -> !currentlyBlocking
        LOCK -> true
        UNLOCK -> false
    }

    companion object {
        /**
         * The action a scanned payload asks for, or null if it isn't a Barrier code.
         * Case-insensitive, and ignores any "?query" part.
         */
        fun fromPayload(payload: String?): TriggerAction? {
            val base = payload?.trim()?.substringBefore('?') ?: return null
            return entries.firstOrNull { it.uri.equals(base, ignoreCase = true) }
        }
    }
}
