package ir.ravand.app.v2.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import ir.ravand.app.v2.FaceHelper
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import kotlin.math.abs

data class FaceCaptureResult(
    val imageBase64: String,
    val descriptorJson: String,
    val descriptor: List<Double>,
    val croppedFace: Bitmap? = null,
)

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Composable
fun FaceCaptureScreen(
    title: String,
    subtitle: String,
    startWithFrontCamera: Boolean = true,
    onCaptured: (FaceCaptureResult) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var useFront by remember { mutableStateOf(startWithFrontCamera) }
    var faceReady by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("در حال جستجوی چهره...") }
    var captureRequested by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPerm) permLauncher.launch(Manifest.permission.CAMERA)
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (hasCameraPerm) {
            key(useFront) {
                val executor = remember { Executors.newSingleThreadExecutor() }
                val detector = remember {
                    val opts = FaceDetectorOptions.Builder()
                        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                        .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                        .setMinFaceSize(0.25f)
                        .build()
                    FaceDetection.getClient(opts)
                }

                DisposableEffect(Unit) {
                    onDispose {
                        runCatching { detector.close() }
                        executor.shutdown()
                    }
                }

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            val provider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setTargetResolution(Size(640, 480))
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()

                            analysis.setAnalyzer(executor) { imageProxy ->
                                val mediaImage = imageProxy.image
                                if (mediaImage != null && !completed) {
                                    val rotation = imageProxy.imageInfo.rotationDegrees
                                    val image = InputImage.fromMediaImage(mediaImage, rotation)
                                    detector.process(image)
                                        .addOnSuccessListener { faces ->
                                            if (faces.isEmpty()) {
                                                faceReady = false
                                                statusText = "صورت خود را درون کادر بیضی قرار دهید"
                                            } else if (faces.size > 1) {
                                                faceReady = false
                                                statusText = "فقط یک نفر باید مقابل دوربین باشد"
                                            } else {
                                                val face = faces.first()
                                                val yawOk = abs(face.headEulerAngleY) < 20f
                                                val pitchOk = abs(face.headEulerAngleX) < 18f
                                                if (!yawOk || !pitchOk) {
                                                    faceReady = false
                                                    statusText = "لطفاً مستقیم به دوربین نگاه کنید"
                                                } else {
                                                    faceReady = true
                                                    statusText = "چهره آماده است — دکمه ثبت را بزنید"
                                                    if (captureRequested && !completed) {
                                                        completed = true
                                                        val rawBmp = imageProxyToBitmap(imageProxy)
                                                        if (rawBmp != null) {
                                                            // مهم: ابتدا تصویر را به جهت ML Kit بچرخان و مستقیم در همان مختصات برش بزن (بدون Mirror قبلی!)
                                                            val rotated = FaceHelper.rotateBitmap(rawBmp, rotation)
                                                            val cropped = FaceHelper.cropFace(rotated, face.boundingBox)
                                                            val desc = FaceHelper.extractDescriptor(cropped)
                                                            val descJson = FaceHelper.descriptorToJson(desc)
                                                            val b64 = FaceHelper.bitmapToJpegBase64(cropped)
                                                            onCaptured(FaceCaptureResult(b64, descJson, desc, cropped))
                                                        } else {
                                                            completed = false
                                                            captureRequested = false
                                                            statusText = "خطا در پردازش تصویر، دوباره تلاش کنید"
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        .addOnCompleteListener { imageProxy.close() }
                                } else {
                                    imageProxy.close()
                                }
                            }

                            val selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                            runCatching {
                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                )
            }

            // راهنمای بیضی چهره
            Canvas(modifier = Modifier.fillMaxSize()) {
                val ovalW = size.width * 0.68f
                val ovalH = ovalW * 1.28f
                val left = (size.width - ovalW) / 2f
                val top = (size.height - ovalH) / 2f - 24f
                drawOval(
                    color = if (faceReady) Color(0xFF21A87A) else Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(ovalW, ovalH),
                    style = Stroke(width = if (faceReady) 8f else 5f),
                )
            }
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("دسترسی به دوربین لازم است", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { permLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("فعال‌سازی دوربین")
                }
            }
        }

        // هدر بالا
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { useFront = !useFront }) {
                Icon(RavandIcons.CameraSwitch, contentDescription = "تعویض دوربین", tint = Color.White)
            }
            IconButton(onClick = onClose) {
                Icon(RavandIcons.Close, contentDescription = "بستن", tint = Color.White)
            }
        }

        // نوار وضعیت و دکمه ثبت
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.6f))
                .navigationBarsPadding()
                .padding(vertical = 20.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                color = if (faceReady) Color(0xFF21A87A).copy(alpha = 0.9f) else Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    statusText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { if (faceReady && !completed) captureRequested = true },
                enabled = faceReady && !completed,
                shape = CircleShape,
                modifier = Modifier.size(72.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF21A87A),
                    disabledContainerColor = Color.Gray,
                ),
            ) {
                Icon(RavandIcons.Camera, contentDescription = "ثبت چهره", modifier = Modifier.size(32.dp))
            }
        }
    }
}

private fun imageProxyToBitmap(imageProxy: ImageProxy): Bitmap? {
    return runCatching {
        val yBuffer = imageProxy.planes[0].buffer
        val uBuffer = imageProxy.planes[1].buffer
        val vBuffer = imageProxy.planes[2].buffer

        val ySize = yBuffer.remaining()
        val uSize = uBuffer.remaining()
        val vSize = vBuffer.remaining()

        val nv21 = ByteArray(ySize + uSize + vSize)
        yBuffer.get(nv21, 0, ySize)
        vBuffer.get(nv21, ySize, vSize)
        uBuffer.get(nv21, ySize + vSize, uSize)

        val yuvImage = YuvImage(nv21, ImageFormat.NV21, imageProxy.width, imageProxy.height, null)
        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(Rect(0, 0, imageProxy.width, imageProxy.height), 90, out)
        val bytes = out.toByteArray()
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}
