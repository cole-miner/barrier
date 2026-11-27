package com.cole.barrier.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.rememberCoroutineScope
import com.cole.barrier.trigger.ParseResult
import com.cole.barrier.trigger.TriggerHandler
import kotlinx.coroutines.launch
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode

/**
 * Full-screen QR scanner.
 *
 * @param onScanned called with each newly-seen QR value; returns whether it was
 *   a valid Barrier code. On Valid the caller is expected to close this screen.
 */
@Composable
fun QrScanScreen(onScanned: suspend (String) -> ParseResult, onClose: () -> Unit) {
    val context = LocalContext.current
    BackHandler(onBack = onClose)

    // Camera is a "dangerous" permission: it must be granted at runtime, not just
    // declared in the manifest. We ask as soon as this screen opens.
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    if (!hasPermission) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Barrier needs the camera to scan your QR code.")
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Grant camera access")
            }
            Button(onClick = onClose) { Text("Cancel") }
        }
        return
    }

    var status by remember { mutableStateOf("Point the camera at your Barrier QR code") }
    // True while a code is being checked (or after a valid one): ignore further codes.
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize()) {
        CameraQrScanner(
            onCode = { value ->
                if (!busy) {
                    busy = true
                    scope.launch {
                        val result = onScanned(value)
                        if (result !is ParseResult.Valid) {
                            status = TriggerHandler.describe(result)
                            busy = false
                        }
                    }
                }
            },
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.6f))
                .safeDrawingPadding()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(status, color = Color.White, style = MaterialTheme.typography.bodyLarge)
            Button(onClick = onClose) { Text("Cancel") }
        }
    }
}

/**
 * Camera preview + live QR detection.
 * CameraX's LifecycleCameraController opens the camera when this screen's
 * lifecycle is active and releases it automatically when it isn't.
 */
@Composable
private fun CameraQrScanner(onCode: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnCode by rememberUpdatedState(onCode)
    val controller = remember { LifecycleCameraController(context) }

    DisposableEffect(lifecycleOwner) {
        val scanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        )
        val mainExecutor = ContextCompat.getMainExecutor(context)
        var lastSeen: String? = null

        controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        controller.setImageAnalysisAnalyzer(
            mainExecutor,
            // MlKitAnalyzer feeds each camera frame into the ML Kit scanner for us.
            MlKitAnalyzer(
                listOf(scanner),
                ImageAnalysis.COORDINATE_SYSTEM_ORIGINAL,
                mainExecutor,
            ) { result ->
                val value = result.getValue(scanner)?.firstOrNull()?.rawValue ?: return@MlKitAnalyzer
                // The same code is seen in many frames per second; only report it once.
                if (value == lastSeen) return@MlKitAnalyzer
                lastSeen = value
                currentOnCode(value)
            }
        )
        controller.bindToLifecycle(lifecycleOwner)

        onDispose {
            controller.unbind()
            scanner.close()
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx -> PreviewView(ctx).also { it.controller = controller } },
    )
}
