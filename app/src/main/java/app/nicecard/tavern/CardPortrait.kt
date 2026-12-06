package app.nicecard.tavern

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.nicecard.tavern.ui.avatarSampleSize
import java.io.ByteArrayOutputStream
import java.io.File

internal fun decodeCardPortrait(file: File): ImageBitmap? = when (CharacterCards.format(file)) {
    CardFormat.Png -> decodeSampledPortrait { BitmapFactory.decodeFile(file.path, it) }
    CardFormat.Charx -> file.inputStream().use { decodeCardPortrait(it.readBounded(CharacterCards.MAX_FILE_BYTES)) }
    CardFormat.Json -> null
}

internal fun decodeCardPortrait(bytes: ByteArray): ImageBitmap? {
    val portrait = CharacterCards.portrait(bytes) ?: return null
    return decodeSampledPortrait { BitmapFactory.decodeByteArray(portrait, 0, portrait.size, it) }
}

private fun decodeSampledPortrait(decode: (BitmapFactory.Options) -> Bitmap?): ImageBitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(options)
    options.inSampleSize = avatarSampleSize(options.outWidth, options.outHeight) ?: return null
    options.inJustDecodeBounds = false
    return decode(options)?.asImageBitmap()
}

internal fun encodeSelectedPortrait(bytes: ByteArray): ByteArray {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    val jpeg = options.outMimeType == "image/jpeg"
    require(jpeg || options.outMimeType == "image/png")
    options.inSampleSize = requireNotNull(avatarSampleSize(options.outWidth, options.outHeight, CharacterCards.MAX_PORTRAIT_EDGE))
    options.inJustDecodeBounds = false
    val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options))
    try {
        val orientation = if (jpeg) ExifInterface(bytes.inputStream()).getAttributeInt(
            ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL,
        ) else ExifInterface.ORIENTATION_NORMAL
        val matrix = Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    setRotate(90f)
                    postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    setRotate(90f)
                    postScale(1f, -1f)
                }
                ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(270f)
            }
        }
        val oriented = if (matrix.isIdentity) bitmap
        else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        try {
            val output = ByteArrayOutputStream()
            check(oriented.compress(Bitmap.CompressFormat.PNG, 100, output))
            return output.toByteArray().also { require(it.size <= CharacterCards.MAX_PORTRAIT_BYTES) }
        } finally {
            if (oriented !== bitmap) oriented.recycle()
        }
    } finally {
        bitmap.recycle()
    }
}
