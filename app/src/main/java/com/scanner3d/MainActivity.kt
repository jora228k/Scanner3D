package com.scanner3d

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics as C
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.ar.core.Config
import com.google.ar.core.Session

class MainActivity : ComponentActivity() {
    private external fun nativeInfo(): String
    private var report by mutableStateOf("Нажмите «Проверить»")

    private val permission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            report = if (ok) diagnose() else "Нет доступа к камере"
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Column(
                    Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Button(onClick = { check() }) { Text("Проверить") }
                    SelectionContainer { Text(report) }
                }
            }
        }
    }

    private fun check() {
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
            report = diagnose()
        else permission.launch(Manifest.permission.CAMERA)
    }

    private fun diagnose(): String = buildString {
        appendLine("${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
        runCatching { System.loadLibrary("scanner3d"); nativeInfo() }
            .onSuccess { appendLine(it) }
            .onFailure { appendLine("C++: $it") }
        runCatching {
            val session = Session(this@MainActivity)
            try {
                session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)
            } finally { session.close() }
        }.onSuccess { appendLine("ARCore: да, Depth API: ${if (it) "да" else "нет"}") }
            .onFailure { appendLine("ARCore: ${it.javaClass.simpleName}") }
        runCatching { cameras() }.onSuccess { append(it) }
            .onFailure { appendLine("Камеры: $it") }
    }

    private fun cameras(): String = buildString {
        val manager = getSystemService(CameraManager::class.java)
        val ids = manager.cameraIdList.toMutableSet()
        manager.cameraIdList.forEach {
            ids += manager.getCameraCharacteristics(it).physicalCameraIds
        }
        for (id in ids) {
            val c = manager.getCameraCharacteristics(id)
            val size = c.get(C.SCALER_STREAM_CONFIGURATION_MAP)
                ?.getOutputSizes(ImageFormat.JPEG)?.maxByOrNull { it.width * it.height }
            appendLine("\nКамера $id (сторона ${c.get(C.LENS_FACING)}, 1 = задняя)")
            appendLine("  фокус, мм: ${c.get(C.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.joinToString()}")
            appendLine("  JPEG: $size")
            appendLine("  мин. фокус, дптр: ${c.get(C.LENS_INFO_MINIMUM_FOCUS_DISTANCE)}")
            appendLine("  калибровка дистанции: ${c.get(C.LENS_INFO_FOCUS_DISTANCE_CALIBRATION)}")
            if (Build.VERSION.SDK_INT >= 31) {
                val max = c.get(C.SCALER_STREAM_CONFIGURATION_MAP_MAXIMUM_RESOLUTION)
                    ?.getOutputSizes(ImageFormat.JPEG)?.maxByOrNull { it.width * it.height }
                appendLine("  макс. режим: ${max ?: "нет"}")
            }
        }
    }
}
