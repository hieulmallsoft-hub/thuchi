package com.sothuchi.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.sothuchi.app.data.PhotoStore
import com.sothuchi.app.ui.tr
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Two ways to get a picture: from the gallery (no permission needed) or from the camera app. */
class PhotoPicker(val gallery: () -> Unit, val camera: () -> Unit)

/** [onPhoto] gets the uri of the picture the person chose or took (read it straight away; it is not kept). */
@Composable
fun rememberPhotoPicker(onPhoto: (Uri) -> Unit): PhotoPicker {
    val context = LocalContext.current
    val latest = rememberUpdatedState(onPhoto)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) latest.value(uri) }
    val shot = remember { File(context.cacheDir, "camera/shot.jpg") }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) latest.value(FileProvider.getUriForFile(context, context.packageName + ".files", shot))
    }
    return remember {
        PhotoPicker(
            gallery = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            camera = {
                shot.parentFile?.mkdirs()
                runCatching { take.launch(FileProvider.getUriForFile(context, context.packageName + ".files", shot)) }
            },
        )
    }
}

/** A picture file shown at no more than [maxSide] px, read off the main thread; null while loading or when there is none. [stamp] changes when the file does. */
@Composable
fun rememberPhoto(file: File, maxSide: Int, stamp: Any? = null): State<ImageBitmap?> =
    produceState<ImageBitmap?>(null, file.path, stamp) {
        value = withContext(Dispatchers.IO) { PhotoStore.load(file, maxSide)?.asImageBitmap() }
    }

/** The photo of a bill, full screen on a dark page; tap anywhere to close. */
@Composable
fun ReceiptViewer(key: Long, onClose: () -> Unit) {
    val context = LocalContext.current
    val photo by rememberPhoto(PhotoStore.receiptFile(context, key), 2000, PhotoStore.version)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.92f)).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
            val img = photo
            if (img != null) Image(img, tr("Bill photo", "Ảnh hóa đơn"), Modifier.fillMaxSize().padding(12.dp), contentScale = ContentScale.Fit)
            else Text(tr("Photo not found", "Không thấy ảnh"), color = Color.White, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** A small square preview of a bill photo. */
@Composable
fun ReceiptThumb(key: Long, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val photo by rememberPhoto(PhotoStore.receiptFile(context, key), 320, PhotoStore.version)
    Box(modifier.size(size).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant)) {
        photo?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}
