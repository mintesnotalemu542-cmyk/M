package com.m9.call

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageProxy
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.*

class MainActivity : ComponentActivity() {
    private var status by mutableStateOf("ፊትህን አሳይ")

    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
            .build()
    )

    private val askCamera =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (it) showCamera() else status = "የካሜራ ፈቃድ ያስፈልጋል"
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        askCamera.launch(Manifest.permission.CAMERA)
    }

    private fun showCamera() {
        val controller = LifecycleCameraController(this)
        controller.cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
        controller.setImageAnalysisAnalyzer(
            ContextCompat.getMainExecutor(this)
        ) { analyze(it) }
        controller.bindToLifecycle(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.systemBarsPadding()) {
                        AndroidView(
                            factory = {
                                PreviewView(it).apply {
                                    implementationMode =
                                        PreviewView.ImplementationMode.COMPATIBLE
                                    this.controller = controller
                                }
                            },
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                        Text(status, Modifier.padding(24.dp))
                    }
                }
            }
        }
    }

    private fun analyze(proxy: ImageProxy) {
        val media = proxy.image ?: return proxy.close()
        val image = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
        detector.process(image)
            .addOnSuccessListener { faces ->
                status = faces.firstOrNull()?.let { describe(it) } ?: "ፊት አልታየም"
            }
            .addOnCompleteListener { proxy.close() }
    }

    private fun describe(face: Face): String {
        val eyes = minOf(
            face.leftEyeOpenProbability ?: 1f,
            face.rightEyeOpenProbability ?: 1f
        )
        val smile = face.smilingProbability ?: 0f
        val upper = face.getContour(FaceContour.UPPER_LIP_BOTTOM)?.points.orEmpty()
        val lower = face.getContour(FaceContour.LOWER_LIP_TOP)?.points.orEmpty()
        val open = upper.isNotEmpty() && lower.isNotEmpty() &&
            (lower[lower.size / 2].y - upper[upper.size / 2].y) /
            face.boundingBox.height() > 0.035f

        return "ዓይን: ${if (eyes < 0.4f) "ተጨፍኗል" else "ክፍት"}\n" +
            "አፍ: ${if (open) "ክፍት" else "ዝግ"}\n" +
            "ፈገግታ: ${(smile * 100).toInt()}%\n" +
            "ጭንቅላት: ${face.headEulerAngleY.toInt()}°"
    }
}
