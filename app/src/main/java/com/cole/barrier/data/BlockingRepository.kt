package com.cole.barrier.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * One DataStore file ("barrier_settings") for the whole app process.
 * The `by preferencesDataStore` delegate guarantees a single instance,
 * which DataStore requires (two instances on one file would corrupt it).
 */
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "barrier_settings")

/**
 * The single source of truth for Barrier's state:
 *  - whether blocking is currently active
 *  - which apps (by package name, e.g. "com.instagram.android") get blocked
 *
 * Everything is exposed as a Flow, so the UI and the blocker service update
 * automatically the moment a tag/QR scan flips the state.
 */
class BlockingRepository(context: Context) {

    private val store = context.applicationContext.dataStore

    val isBlocking: Flow<Boolean> = store.data.map { it[KEY_BLOCKING] ?: false }

    val blockedPackages: Flow<Set<String>> = store.data.map { it[KEY_BLOCKED_PACKAGES] ?: emptySet() }

    data class Change(val before: Boolean, val after: Boolean)

    /**
     * Atomically reads the current blocking state, computes the new one with
     * [transform], saves it, and reports both. DataStore's edit{} runs as a
     * transaction, so two scans at the same moment can't interleave.
     */
    suspend fun updateBlocking(transform: (currentlyBlocking: Boolean) -> Boolean): Change {
        var change = Change(before = false, after = false)
        store.edit { prefs ->
            val before = prefs[KEY_BLOCKING] ?: false
            val after = transform(before)
            prefs[KEY_BLOCKING] = after
            change = Change(before, after)
        }
        return change
    }

    suspend fun setBlocked(packageName: String, blocked: Boolean) {
        store.edit { prefs ->
            val current = prefs[KEY_BLOCKED_PACKAGES] ?: emptySet()
            prefs[KEY_BLOCKED_PACKAGES] = if (blocked) current + packageName else current - packageName
        }
    }

    private companion object {
        val KEY_BLOCKING = booleanPreferencesKey("blocking_enabled")
        val KEY_BLOCKED_PACKAGES = stringSetPreferencesKey("blocked_packages")
    }
}
