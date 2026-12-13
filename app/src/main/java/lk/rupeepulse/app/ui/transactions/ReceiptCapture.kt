package lk.rupeepulse.app.ui.transactions

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import java.io.File

internal class ReceiptCapture(
    val openCamera: () -> Unit,
    val openGallery: () -> Unit,
)

@Composable
internal fun rememberReceiptCapture(
    onBitmap: (Bitmap) -> Unit,
    onGallery: (Uri) -> Unit,
): ReceiptCapture {
    val context = LocalContext.current
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
            if (bitmap != null) onBitmap(bitmap)
        }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) camera.launch(null)
        }
    val gallery =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) onGallery(uri)
        }
    return ReceiptCapture(
        openCamera = {
            val granted =
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
            if (granted) camera.launch(null) else permission.launch(Manifest.permission.CAMERA)
        },
        openGallery = {
            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
    )
}

@Composable
internal fun ReceiptSourceDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    capture: ReceiptCapture,
) {
    if (!visible) return
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedContainer,
        title = { Text("Scan Receipt", color = PrimaryText) },
        text = { Text("Use the camera or pick a screenshot from the gallery.", color = SecondaryText) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                capture.openCamera()
            }) {
                Text("Camera", color = IncomeGreen)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onDismiss()
                capture.openGallery()
            }) {
                Text("Gallery", color = PrimaryText)
            }
        },
    )
}

@Composable
internal fun ReceiptPreview(
    absolutePath: String,
    onClose: () -> Unit,
    onReplace: (() -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(OledBlack),
        ) {
            AsyncImage(
                model = File(absolutePath),
                contentDescription = "Receipt",
                contentScale = ContentScale.Fit,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }.pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val next = (scale * zoom).coerceIn(1f, 5f)
                                scale = next
                                offset = if (next == 1f) Offset.Zero else offset + pan
                            }
                        },
            )
            TextButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd)) {
                Text("Close", color = PrimaryText)
            }
            if (onReplace != null) {
                TextButton(onClick = onReplace, modifier = Modifier.align(Alignment.TopStart)) {
                    Text("Replace", color = PrimaryText)
                }
            }
        }
    }
}
