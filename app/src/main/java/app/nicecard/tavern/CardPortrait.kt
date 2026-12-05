package app.nicecard.tavern

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.nicecard.tavern.ui.avatarSampleSize
import java.io.File

internal fun decodeCardPortrait(file: File): ImageBitmap? =
    decodeSampledPortrait { BitmapFactory.decodeFile(file.path, it) }

internal fun decodeCardPortrait(bytes: ByteArray): ImageBitmap? =
    decodeSampledPortrait { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, it) }

private fun decodeSampledPortrait(decode: (BitmapFactory.Options) -> android.graphics.Bitmap?): ImageBitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(options)
    options.inSampleSize = avatarSampleSize(options.outWidth, options.outHeight) ?: return null
    options.inJustDecodeBounds = false
    return decode(options)?.asImageBitmap()
}
