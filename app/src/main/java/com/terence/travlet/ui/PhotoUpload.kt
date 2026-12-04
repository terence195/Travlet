package com.terence.travlet.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.common.InputImage
import com.terence.travlet.data.PhotoStore
import com.terence.travlet.scan.DetectedPrice
import com.terence.travlet.scan.Recognizers
import com.terence.travlet.scan.TextScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Uploading a receipt photo from the camera roll, from any screen. */
class PhotoUpload internal constructor() {
    /** True while the photo is being opened and read. */
    var busy by mutableStateOf(false)
        internal set

    internal var open: () -> Unit = {}

    /** Opens the photo picker. */
    fun pick() {
        if (!busy) open()
    }
}

/**
 * Lets a screen upload a receipt photo: [PhotoUpload.pick] opens Android's photo picker
 * (no permission needed), reads the prices like a camera scan, then calls [onPricesFound].
 * If nothing is found, a short message says so.
 */
@Composable
fun rememberPhotoUpload(
    localCurrency: String,
    onPricesFound: (prices: List<DetectedPrice>, photoPath: String?) -> Unit,
): PhotoUpload {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recognizer = remember(localCurrency) { Recognizers.forCurrency(localCurrency) }
    val state = remember { PhotoUpload() }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        state.busy = true
        scope.launch {
            val photo = withContext(Dispatchers.IO) { loadPickedPhoto(context, uri) }
            if (photo == null) {
                state.busy = false
                Toast.makeText(context, "Couldn't open that photo. Try another one.", Toast.LENGTH_SHORT).show()
                return@launch
            }
            recognizer.process(InputImage.fromBitmap(photo, 0))
                .addOnSuccessListener { result ->
                    val prices = TextScanner.findPrices(result)
                    if (prices.isEmpty()) {
                        state.busy = false
                        Toast.makeText(context, "No prices found in that photo.", Toast.LENGTH_SHORT).show()
                    } else {
                        scope.launch {
                            val path = withContext(Dispatchers.IO) {
                                runCatching { PhotoStore.save(context, photo, 0) }.getOrNull()
                            }
                            state.busy = false
                            onPricesFound(prices, path)
                        }
                    }
                }
                .addOnFailureListener {
                    state.busy = false
                    Toast.makeText(context, "Couldn't read the text. Try again.", Toast.LENGTH_SHORT).show()
                }
        }
    }

    state.open = { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    return state
}

/** Largest side for a photo from the camera roll: big enough to read, small enough for memory. */
private const val MAX_SIDE = 3000

/** Opens a photo picked from the camera roll, upright and at most [MAX_SIDE] px. null if it can't be read. */
internal fun loadPickedPhoto(context: Context, uri: Uri): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= 28) {
        // ImageDecoder also turns the photo upright for you.
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > MAX_SIDE) {
                val s = MAX_SIDE.toFloat() / longest
                decoder.setTargetSize((info.size.width * s).toInt(), (info.size.height * s).toInt())
            }
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }
}.getOrNull()
