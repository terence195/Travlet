package com.terence.travlet.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.terence.travlet.data.PhotoStore
import com.terence.travlet.scan.DetectedPrice
import com.terence.travlet.scan.Recognizers
import com.terence.travlet.scan.TextScanner
import com.terence.travlet.ui.theme.CameraDark
import com.terence.travlet.ui.theme.Ink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The camera screen: scan a price, or pick a photo from the camera roll. */
@Composable
fun ScanScreen(
    /** The currency prices are in on this trip: decides which script the scanner reads. */
    localCurrency: String,
    onPricesFound: (prices: List<DetectedPrice>, photoPath: String?) -> Unit,
    onOpenTrip: () -> Unit,
    onAddManually: () -> Unit,
    onOpenTrips: () -> Unit,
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
    // Without the camera you can still read a photo from the camera roll.
    val upload = rememberPhotoUpload(localCurrency, onPricesFound)

    Box(Modifier.fillMaxSize().background(CameraDark)) {
        if (hasPermission) {
            CameraWithScan(localCurrency, onPricesFound, onOpenTrip, onAddManually, onOpenTrips)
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
                TextButton(onClick = { upload.pick() }, enabled = !upload.busy) {
                    Text(
                        if (upload.busy) "Reading prices…" else "Upload a photo instead",
                        color = Color.White, style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

private const val HINT = "Fill the frame with the receipt or price tag, hold still, then tap"

// Size of the white aiming frame. The whole photo is read; the frame just helps you aim.
private val FRAME_WIDTH = 320.dp
private val FRAME_HEIGHT = 460.dp

@Composable
private fun CameraWithScan(
    localCurrency: String,
    onPricesFound: (List<DetectedPrice>, String?) -> Unit,
    onOpenTrip: () -> Unit,
    onAddManually: () -> Unit,
    onOpenTrips: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val imageCapture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
    }
    // The text model for the writing system used in the trip's country.
    val recognizer = remember(localCurrency) { Recognizers.forCurrency(localCurrency) }
    var scanning by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf(HINT) }

    // What the reader saw on the last scan that found no price, so you can check it.
    var lastTextRead by remember { mutableStateOf<String?>(null) }
    var showTextRead by remember { mutableStateOf(false) }

    /** Reads the prices on an upright photo, from the camera or the camera roll. */
    fun readPhoto(photo: Bitmap) {
        recognizer.process(InputImage.fromBitmap(photo, 0))
            .addOnSuccessListener { result ->
                val prices = TextScanner.findPrices(result)
                if (prices.isEmpty()) {
                    lastTextRead = result.text
                    message = if (result.text.isBlank()) {
                        "Couldn't read any text. Use a sharp photo with good light and try again."
                    } else {
                        "Read some text but no prices. Try again, or tap Show what was read."
                    }
                    scanning = false
                } else {
                    scope.launch {
                        val photoPath = withContext(Dispatchers.IO) {
                            runCatching { PhotoStore.save(context, photo, 0) }.getOrNull()
                        }
                        message = HINT
                        scanning = false
                        onPricesFound(prices, photoPath)
                    }
                }
            }
            .addOnFailureListener {
                message = "Couldn't read the text. Try again."
                scanning = false
            }
    }

    // Android's photo picker needs no storage permission.
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null || scanning) return@rememberLauncherForActivityResult
        scanning = true
        message = "Reading prices…"
        lastTextRead = null
        scope.launch {
            val photo = withContext(Dispatchers.IO) { loadPickedPhoto(context, uri) }
            if (photo == null) {
                message = "Couldn't open that photo. Try another one."
                scanning = false
            } else {
                readPhoto(photo)
            }
        }
    }

    fun scan() {
        if (scanning) return
        scanning = true
        message = "Reading prices…"
        lastTextRead = null
        imageCapture.takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val whole = image.toBitmap()
                    val rotation = image.imageInfo.rotationDegrees
                    image.close()
                    scope.launch {
                        // Read the whole photo, turned upright. The frame on screen is only an
                        // aiming guide, so long receipts are never cut off.
                        val photo = withContext(Dispatchers.Default) { upright(whole, rotation) }
                        readPhoto(photo)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    message = "Couldn't take the photo. Try again."
                    scanning = false
                }
            },
        )
    }

    Box(Modifier.fillMaxSize()) {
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
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
        )

        ScanFrame(Modifier.align(Alignment.Center).size(width = FRAME_WIDTH, height = FRAME_HEIGHT))

        Box(Modifier.statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
            RoundIconButton(MenuIcon, "All trips", onOpenTrips, container = Glass, content = Color.White)
        }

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
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(message, color = Color(0xFFE4E8EE), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                if (lastTextRead?.isNotBlank() == true) {
                    TextButton(onClick = { showTextRead = true }) {
                        Text("Show what was read", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
                TextButton(onClick = onAddManually) {
                    Text("Or type it in", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(WalletIcon, "Trip budget", onOpenTrip, container = Color(0x24FFFFFF), content = Color.White, size = 52.dp)
                ShutterButton(scanning = scanning, onClick = ::scan)
                RoundIconButton(
                    GalleryIcon, "Choose a photo",
                    { if (!scanning) pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    container = Color(0x24FFFFFF), content = Color.White, size = 52.dp,
                )
            }
        }
    }

    if (showTextRead) {
        AlertDialog(
            onDismissRequest = { showTextRead = false },
            title = { Text("What the camera read") },
            text = {
                Text(
                    lastTextRead.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = { showTextRead = false }) { Text("Close") } },
        )
    }
}

/** Turns the photo the right way up. */
private fun upright(photo: Bitmap, rotationDegrees: Int): Bitmap {
    if (rotationDegrees == 0) return photo
    val turn = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
    return Bitmap.createBitmap(photo, 0, 0, photo.width, photo.height, turn, true)
}

private val Glass = Color(0xB8141820)

@Composable
private fun ShutterButton(scanning: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(80.dp).border(4.dp, Color.White, CircleShape)) {
        if (scanning) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
        } else {
            Box(Modifier.size(60.dp).background(Color.White, CircleShape))
        }
    }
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
