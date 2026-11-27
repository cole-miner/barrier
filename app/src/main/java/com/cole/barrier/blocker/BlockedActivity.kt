package com.cole.barrier.blocker

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.cole.barrier.BarrierApp
import com.cole.barrier.ui.theme.BarrierTheme
import kotlinx.coroutines.launch

/**
 * Shown on top of a blocked app. The way out is "Go home": pressing Back is
 * redirected there too, because going "back" would reveal the blocked app.
 * (If the user reopens the blocked app, the service just shows this again.)
 *
 * If the barrier is lowered while this is showing (e.g. you scan your Unlock
 * tag), it closes itself, revealing the now-unblocked app underneath.
 */
class BlockedActivity : ComponentActivity() {

    /** Compose state, so the text updates if we're re-launched for a different app. */
    private val appLabel = mutableStateOf("This app")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        updateLabel(intent)

        // Close as soon as blocking turns off. repeatOnLifecycle only collects
        // while we're visible, and stops automatically when we're not.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                (application as BarrierApp).repository.isBlocking.collect { blocking ->
                    if (!blocking) finish()
                }
            }
        }

        setContent {
            BarrierTheme {
                BackHandler { goHome() }
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Barrier is up", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            "${appLabel.value} is blocked. Scan your Barrier tag to lower it.",
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                        )
                        Button(onClick = ::goHome) { Text("Go home") }
                    }
                }
            }
        }
    }

    /** singleTask: if we're already showing, Android re-uses us and calls this instead of onCreate. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        updateLabel(intent)
    }

    private fun updateLabel(intent: Intent?) {
        appLabel.value = intent?.getStringExtra(EXTRA_PACKAGE)?.let(::labelFor) ?: "This app"
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }

    private fun labelFor(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        pkg
    }

    companion object {
        const val EXTRA_PACKAGE = "blocked_package"
    }
}
