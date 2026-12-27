package dev.nila.money.capture

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.TimeUnit

/** Called on Dispatchers.IO. Downsample before decoding so large phone photos fit in memory. */
object ReceiptReader {
    fun scan(context: Context, uri: Uri): PaymentText.Receipt {
        val resolver = context.contentResolver
        fun stream() = requireNotNull(resolver.openInputStream(uri))
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        stream().use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outHeight in 1..50000 && bounds.outWidth in 1..50000)
        val options = BitmapFactory.Options()
        while (maxOf(bounds.outHeight, bounds.outWidth) / options.inSampleSize.coerceAtLeast(1) > 2700) {
            options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
        }
        val orientation = runCatching { stream().use { ExifInterface(it).rotationDegrees } }.getOrDefault(0)
        val bitmap = requireNotNull(stream().use { BitmapFactory.decodeStream(it, null, options) })
        val input = InputImage.fromBitmap(bitmap, orientation)
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            val result = Tasks.await(client.process(input), 35, TimeUnit.SECONDS)
            PaymentText.receipt(result.text)
        } finally {
            client.close()
        }
    }
}
