package com.cole.barrier

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cole.barrier.trigger.ParseResult
import com.cole.barrier.trigger.TriggerAction
import com.cole.barrier.ui.AppPickerScreen
import com.cole.barrier.ui.HomeScreen
import com.cole.barrier.ui.QrScanScreen
import com.cole.barrier.ui.TriggersScreen
import com.cole.barrier.ui.WriteTagScreen
import com.cole.barrier.ui.theme.BarrierTheme
import kotlinx.coroutines.launch

/** Which screen is showing. A full navigation library is overkill for a handful of screens. */
private enum class Screen { HOME, APP_PICKER, QR_SCAN, TRIGGERS, WRITE_TAG }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as BarrierApp

        setContent {
            BarrierTheme {
                // collectAsStateWithLifecycle turns the repository's Flows into
                // Compose state, so the UI redraws whenever the stored values change.
                val isBlocking by app.repository.isBlocking.collectAsStateWithLifecycle(initialValue = false)
                val blocked by app.repository.blockedPackages.collectAsStateWithLifecycle(initialValue = emptySet())

                // rememberSaveable keeps these across rotation (enums are saveable).
                var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
                var tagAction by rememberSaveable { mutableStateOf(TriggerAction.TOGGLE) }
                val scope = rememberCoroutineScope()

                Surface {
                    when (screen) {
                        Screen.HOME -> HomeScreen(
                            isBlocking = isBlocking,
                            blockedCount = blocked.size,
                            onScanQr = { screen = Screen.QR_SCAN },
                            onOpenTriggers = { screen = Screen.TRIGGERS },
                            onChooseApps = { screen = Screen.APP_PICKER },
                            onSimulateScan = { scope.launch { app.triggers.apply(TriggerAction.TOGGLE) } },
                        )

                        Screen.APP_PICKER -> AppPickerScreen(
                            blocked = blocked,
                            onToggle = { pkg, block -> scope.launch { app.repository.setBlocked(pkg, block) } },
                            onClose = { screen = Screen.HOME },
                        )

                        Screen.QR_SCAN -> QrScanScreen(
                            onScanned = { value ->
                                val result = app.triggers.handle(value)
                                if (result is ParseResult.Valid) screen = Screen.HOME
                                result
                            },
                            onClose = { screen = Screen.HOME },
                        )

                        Screen.TRIGGERS -> TriggersScreen(
                            onWriteTag = { action ->
                                tagAction = action
                                screen = Screen.WRITE_TAG
                            },
                            onClose = { screen = Screen.HOME },
                        )

                        Screen.WRITE_TAG -> WriteTagScreen(
                            action = tagAction,
                            onClose = { screen = Screen.TRIGGERS },
                        )
                    }
                }
            }
        }
    }
}
