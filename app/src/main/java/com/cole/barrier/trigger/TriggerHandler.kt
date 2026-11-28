package com.cole.barrier.trigger

import android.content.Context
import android.widget.Toast
import com.cole.barrier.data.BlockingRepository

/** Turns a scan (NFC, QR, or link) into a state change, so every path behaves identically. */
class TriggerHandler(
    private val context: Context,
    private val repository: BlockingRepository,
) {

    /** Applies [payload] if it's a Barrier code. Returns false if it isn't. */
    suspend fun handle(payload: String?): Boolean {
        val action = TriggerAction.fromPayload(payload) ?: return false
        apply(action)
        return true
    }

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
        const val NOT_BARRIER_MESSAGE = "That's not a Barrier code"
    }
}
