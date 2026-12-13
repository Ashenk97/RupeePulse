package lk.rupeepulse.app.core.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReceiptStorageManager
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        fun decode(uri: Uri): Bitmap? =
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val longest = maxOf(info.size.width, info.size.height)
                        if (longest > MAX_EDGE) {
                            val sample = Integer.highestOneBit(longest / MAX_EDGE).coerceAtLeast(1)
                            decoder.setTargetSampleSize(sample)
                        }
                    }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
            } catch (_: Exception) {
                null
            }

        /** Compresses [bitmap] into `filesDir/receipts` and returns the relative path. */
        fun save(bitmap: Bitmap): String {
            val prepared = scale(bitmap)
            val directory = File(context.filesDir, DIRECTORY).apply { mkdirs() }
            val name = "receipt-${UUID.randomUUID()}.jpg"
            val file = File(directory, name)
            try {
                FileOutputStream(file).use { stream ->
                    check(prepared.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)) {
                        "Couldn't save the receipt photo"
                    }
                }
            } catch (error: Exception) {
                file.delete()
                throw error
            } finally {
                if (prepared !== bitmap) prepared.recycle()
            }
            return "$DIRECTORY/$name"
        }

        fun resolve(relativePath: String?): File? {
            if (relativePath.isNullOrBlank()) return null
            val root = File(context.filesDir, DIRECTORY).canonicalFile
            val file = File(context.filesDir, relativePath).canonicalFile
            if (!file.path.startsWith(root.path + File.separator)) return null
            return file.takeIf { it.isFile }
        }

        fun delete(relativePath: String?) {
            resolve(relativePath)?.delete()
        }

        private fun scale(source: Bitmap): Bitmap {
            val longest = maxOf(source.width, source.height)
            if (longest <= MAX_EDGE || longest <= 0) return source
            val ratio = MAX_EDGE.toFloat() / longest.toFloat()
            val width = (source.width * ratio).toInt().coerceAtLeast(1)
            val height = (source.height * ratio).toInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(source, width, height, true)
        }

        private companion object {
            const val DIRECTORY = "receipts"
            const val MAX_EDGE = 1600
            const val JPEG_QUALITY = 80
        }
    }
