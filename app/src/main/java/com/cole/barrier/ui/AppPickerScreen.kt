package com.cole.barrier.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import com.cole.barrier.data.KnownDistractions
import com.cole.barrier.util.FuzzyMatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap,
    /** Non-null for apps that are risky to block (phone, settings). */
    val warning: String? = null,
    /** Position in the "Common distractions" list, or null if not a known one. */
    val distractionRank: Int? = null,
)

/** Checklist of launchable apps with fuzzy search; ticking one adds it to the block list. */
@Composable
fun AppPickerScreen(
    blocked: Set<String>,
    onToggle: (packageName: String, blocked: Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    BackHandler(onBack = onClose)

    // Querying installed apps and loading icons is slow-ish, so do it off the
    // main thread. produceState starts as null (= loading) and updates once done.
    val apps by produceState<List<InstalledApp>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
    }
    var query by rememberSaveable { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClose) { Text("Back") }
            Text("Apps to block", style = MaterialTheme.typography.titleLarge)
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            singleLine = true,
            placeholder = { Text("Search apps") },
            trailingIcon = if (query.isNotEmpty()) {
                { TextButton(onClick = { query = "" }) { Text("Clear") } }
            } else null,
        )
        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }

        // Recomputed only when the app list or the query changes.
        val sections = remember(list, query) { rankApps(list, query) }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            if (query.isBlank()) {
                if (sections.suggested.isNotEmpty()) {
                    item(key = "header-suggested") { SectionHeader("Common distractions") }
                    items(sections.suggested, key = { "s-" + it.packageName }) { app ->
                        AppRow(app, app.packageName in blocked, onToggle)
                    }
                    item(key = "header-all") { SectionHeader("All apps") }
                }
                items(sections.others, key = { it.packageName }) { app ->
                    AppRow(app, app.packageName in blocked, onToggle)
                }
            } else {
                if (sections.others.isEmpty()) {
                    item(key = "empty") {
                        Text("No apps match \"$query\"", modifier = Modifier.padding(16.dp))
                    }
                }
                items(sections.others, key = { it.packageName }) { app ->
                    AppRow(app, app.packageName in blocked, onToggle)
                }
            }
        }
    }
}

private class Sections(val suggested: List<InstalledApp>, val others: List<InstalledApp>)

/**
 * No query: known distractions first (in KnownDistractions order), then
 * everything else alphabetically.
 * With a query: only fuzzy matches, best first; known distractions get a
 * small boost so "x" puts X above other apps containing an x.
 */
private fun rankApps(apps: List<InstalledApp>, query: String): Sections {
    if (query.isBlank()) {
        val (suggested, others) = apps.partition { it.distractionRank != null }
        return Sections(suggested.sortedBy { it.distractionRank }, others)
    }
    val matches = apps.mapNotNull { app ->
        // Match the visible name, or (slightly penalised) the package name.
        val labelScore = FuzzyMatch.score(query, app.label)
        val packageScore = FuzzyMatch.score(query, app.packageName)?.minus(10)
        val best = listOfNotNull(labelScore, packageScore).maxOrNull() ?: return@mapNotNull null
        val boost = if (app.distractionRank != null) 5 else 0
        app to best + boost
    }
    return Sections(
        suggested = emptyList(),
        others = matches.sortedWith(
            compareByDescending<Pair<InstalledApp, Int>> { it.second }.thenBy { it.first.label.lowercase() }
        ).map { it.first },
    )
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun AppRow(app: InstalledApp, isBlocked: Boolean, onToggle: (String, Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(app.packageName, !isBlocked) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Image(app.icon, contentDescription = null, modifier = Modifier.size(40.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.bodyLarge)
            Text(app.packageName, style = MaterialTheme.typography.bodySmall)
            app.warning?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        Checkbox(checked = isBlocked, onCheckedChange = { onToggle(app.packageName, it) })
    }
}

/**
 * Every app with a launcher icon, except Barrier itself.
 * Seeing other apps requires the <queries> entries in AndroidManifest.xml
 * (Android 11+ "package visibility").
 */
private fun loadLaunchableApps(context: Context): List<InstalledApp> {
    val pm = context.packageManager

    // Ask Android which apps handle "dial a number" and "open settings" rather
    // than hard-coding package names, since those differ between manufacturers.
    val dialers = query(pm, Intent(Intent.ACTION_DIAL, "tel:".toUri())).map { it.activityInfo.packageName }.toSet()
    val settingsApps = query(pm, Intent(Settings.ACTION_SETTINGS)).map { it.activityInfo.packageName }.toSet()

    return query(pm, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER))
        .map { it.activityInfo.applicationInfo }
        .filter { it.packageName != context.packageName }
        .distinctBy { it.packageName }
        .map { info ->
            InstalledApp(
                packageName = info.packageName,
                label = pm.getApplicationLabel(info).toString(),
                icon = pm.getApplicationIcon(info).toBitmap(96, 96).asImageBitmap(),
                warning = when (info.packageName) {
                    in dialers -> "Careful: you may need this in an emergency"
                    in settingsApps -> "Careful: blocking Settings makes Barrier harder to change"
                    else -> null
                },
                distractionRank = KnownDistractions.rank(info.packageName),
            )
        }
        .sortedBy { it.label.lowercase() }
}

private fun query(pm: PackageManager, intent: Intent): List<ResolveInfo> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(intent, 0)
    }
