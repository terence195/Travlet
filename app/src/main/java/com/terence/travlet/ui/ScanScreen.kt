package com.terence.travlet.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.terence.travlet.data.ExchangeRates
import com.terence.travlet.scan.DetectedPrice
import com.terence.travlet.scan.TextScanner
import com.terence.travlet.ui.theme.CameraDark
import com.terence.travlet.ui.theme.Ink

/** Screen 1: camera, currency picker and the scan button. */
@Composable
fun ScanScreen(
    localCurrency: String,
    onLocalCurrencyChange: (String) -> Unit,
    onPricesFound: (List<DetectedPrice>) -> Unit,
    onOpenTrip: () -> Unit,
    onOpenSpending: () -> Unit,
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val askPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) { if (!hasPermission) askPermission.launch(Manifest.permission.CAMERA) }

    Box(Modifier.fillMaxSize().background(CameraDark)) {
        if (hasPermission) {
            CameraWithScan(
                localCurrency = localCurrency,
                onLocalCurrencyChange = onLocalCurrencyChange,
                onPricesFound = onPricesFound,
                onOpenTrip = onOpenTrip,
                onOpenSpending = onOpenSpending,
            )
        } else {
            Column(
                Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    "Travlet needs the camera to read prices.",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = { askPermission.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Ink),
                ) { Text("Allow camera") }
            }
        }
    }
}

@Composable
private fun CameraWithScan(
    localCurrency: String,
    onLocalCurrencyChange: (String) -> Unit,
    onPricesFound: (List<DetectedPrice>) -> Unit,
    onOpenTrip: () -> Unit,
    onOpenSpending: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val imageCapture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
    }
    val recognizer = remember { TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()) }
    var scanning by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Point at a price tag or menu, then tap to scan") }

    fun scan() {
        if (scanning) return
        scanning = true
        imageCapture.takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val input = InputImage.fromBitmap(image.toBitmap(), image.imageInfo.rotationDegrees)
                    image.close()
                    recognizer.process(input)
                        .addOnSuccessListener { result ->
                            val prices = TextScanner.findPrices(result)
                            if (prices.isEmpty()) {
                                message = "No prices found. Move closer and try again."
                            } else {
                                onPricesFound(prices)
                            }
                        }
                        .addOnFailureListener { message = "Couldn't read the text. Try again." }
                        .addOnCompleteListener { scanning = false }
                }

                override fun onError(exception: ImageCaptureException) {
                    message = "Couldn't take the photo. Try again."
                    scanning = false
                }
            },
        )
    }

    Box(Modifier.fillMaxSize()) {
        // Live camera preview
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                providerFuture.addListener({
                    val provider = providerFuture.get()
                    val preview = Preview.Builder().build()
                    preview.setSurfaceProvider(previewView.surfaceProvider)
                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture,
                    )
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
        )

        ScanFrame(Modifier.align(Alignment.Center).size(width = 290.dp, height = 330.dp))

        // Top bar: trip name and currency picker
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onOpenTrip,
                shape = CircleShape,
                colors = ButtonDefaults.textButtonColors(containerColor = Glass, contentColor = Color.White),
            ) { Text("Tokyo trip", style = MaterialTheme.typography.labelLarge) }

            CurrencyPicker(localCurrency, onLocalCurrencyChange)
        }

        // Bottom: hint and buttons
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6141820))))
                .navigationBarsPadding()
                .padding(start = 28.dp, end = 28.dp, top = 40.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Text(message, color = Color(0xFFE4E8EE), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(WalletIcon, "Trip budget", onOpenTrip)
                ShutterButton(scanning = scanning, onClick = ::scan)
                RoundIconButton(ChartIcon, "Spending charts", onOpenSpending)
            }
        }
    }
}

private val Glass = Color(0xB8141820)

@Composable
private fun CurrencyPicker(selected: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(
            onClick = { open = true },
            shape = CircleShape,
            colors = ButtonDefaults.textButtonColors(containerColor = Glass, contentColor = Color.White),
        ) { Text("$selected to HKD", style = MaterialTheme.typography.labelLarge) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ExchangeRates.supported.filter { it != "HKD" }.forEach { code ->
                DropdownMenuItem(text = { Text(code) }, onClick = { onSelect(code); open = false })
            }
        }
    }
}

@Composable
private fun ShutterButton(scanning: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(80.dp).border(4.dp, Color.White, CircleShape),
    ) {
        if (scanning) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
        } else {
            Box(Modifier.size(60.dp).background(Color.White, CircleShape))
        }
    }
}

@Composable
private fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(52.dp),
        colors = IconButtonDefaults.iconButtonColors(containerColor = Color(0x24FFFFFF), contentColor = Color.White),
    ) { Icon(icon, contentDescription = description) }
}

/** The four white corners that show where to aim. */
@Composable
private fun ScanFrame(modifier: Modifier) {
    Canvas(modifier) {
        val len = 28.dp.toPx()
        val stroke = 3.dp.toPx()
        val w = size.width
        val h = size.height
        val corners = listOf(
            Offset(0f, 0f) to Offset(1f, 1f),
            Offset(w, 0f) to Offset(-1f, 1f),
            Offset(0f, h) to Offset(1f, -1f),
            Offset(w, h) to Offset(-1f, -1f),
        )
        for ((p, d) in corners) {
            drawLine(Color.White, p, Offset(p.x + d.x * len, p.y), stroke, StrokeCap.Round)
            drawLine(Color.White, p, Offset(p.x, p.y + d.y * len), stroke, StrokeCap.Round)
        }
    }
}

// Simple stroke icons, so the project doesn't need the extended icons library.
private fun strokeIcon(name: String, pathData: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = PathParser().parsePathString(pathData).toNodes(),
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
        )
    }.build()

val WalletIcon = strokeIcon("Wallet", "M5 6h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2zM3 10h18M16 15h2")
val ChartIcon = strokeIcon("Chart", "M4 20V10M10 20V4M16 20v-7M22 20H2")
val BackIcon = strokeIcon("Back", "M15 18l-6-6 6-6")
