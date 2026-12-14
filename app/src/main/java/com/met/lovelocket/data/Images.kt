package com.met.lovelocket.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Every photo becomes a centered 1080 px square JPEG, the same shape as the viewfinder. */
object Images {
    private const val SIZE = 1080
    private val worker = Executors.newSingleThreadExecutor()

    fun squareJpeg(src: Bitmap, rotation: Int = 0, mirror: Boolean = false): ByteArray {
        val side = min(src.width, src.height)
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        val scale = min(1f, SIZE.toFloat() / side)
        val m = Matrix().apply {
            postScale(scale, scale)
            postRotate(rotation.toFloat())
            if (mirror) postScale(-1f, 1f)
        }
        val square = Bitmap.createBitmap(src, x, y, side, side, m, true)
        return ByteArrayOutputStream().use { out ->
            square.compress(Bitmap.CompressFormat.JPEG, 86, out)
            out.toByteArray()
        }
    }

    fun fromUri(ctx: Context, uri: Uri): ByteArray {
        val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { dec, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val k = min(1f, SIZE.toFloat() / min(w, h))
            dec.setTargetSize(max(1, (w * k).roundToInt()), max(1, (h * k).roundToInt()))
            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        return squareJpeg(bmp)
    }

    /** Takes a photo, then rotates, mirrors (front camera) and crops it off the main thread. */
    suspend fun capture(ic: ImageCapture, mirror: Boolean): ByteArray = suspendCancellableCoroutine { cont ->
        ic.takePicture(worker, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                try {
                    val bmp = image.toBitmap()
                    val rotation = image.imageInfo.rotationDegrees
                    cont.resume(squareJpeg(bmp, rotation, mirror))
                } catch (e: Throwable) {
                    cont.resumeWithException(e)
                } finally {
                    image.close()
                }
            }

            override fun onError(exception: ImageCaptureException) {
                cont.resumeWithException(exception)
            }
        })
    }
}
