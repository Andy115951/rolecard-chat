package app.nicecard.tavern

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.nicecard.tavern.ui.avatarSampleSize
import java.io.ByteArrayOutputStream
import java.io.File

internal fun decodeCardPortrait(file: File): ImageBitmap? = decodeCardPortrait(file, 256)

internal fun decodeCardPortrait(file: File, edge: Int): ImageBitmap? = when (CharacterCards.format(file)) {
    CardFormat.Png -> decodeSampledPortrait(edge) { BitmapFactory.decodeFile(file.path, it) }
    CardFormat.Charx -> file.inputStream().use { decodeCardPortrait(it.readBounded(CharacterCards.MAX_FILE_BYTES), edge) }
    CardFormat.Json -> null
}

internal fun decodeCardPortrait(bytes: ByteArray): ImageBitmap? = decodeCardPortrait(bytes, 256)

internal fun decodeCardPortrait(bytes: ByteArray, edge: Int): ImageBitmap? {
    val portrait = CharacterCards.portrait(bytes) ?: return null
    return decodeSampledPortrait(edge) { BitmapFactory.decodeByteArray(portrait, 0, portrait.size, it) }
}

private fun decodeSampledPortrait(edge: Int = 256, decode: (BitmapFactory.Options) -> Bitmap?): ImageBitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(options)
    options.inSampleSize = avatarSampleSize(options.outWidth, options.outHeight, edge) ?: return null
    options.inJustDecodeBounds = false
    return decode(options)?.asImageBitmap()
}

internal fun encodeSelectedPortrait(bytes: ByteArray): ByteArray =
    withOrientedPhoto(bytes, CharacterCards.MAX_PORTRAIT_EDGE) { photo ->
        val output = ByteArrayOutputStream()
        check(photo.compress(Bitmap.CompressFormat.PNG, 100, output))
        output.toByteArray().also { require(it.size <= CharacterCards.MAX_PORTRAIT_BYTES) }
    }

internal fun encodeSelectedChatImage(bytes: ByteArray): ChatImage =
    withOrientedPhoto(bytes, MAX_CHAT_IMAGE_EDGE) { photo ->
        val flattened = Bitmap.createBitmap(photo.width, photo.height, Bitmap.Config.ARGB_8888)
        try {
            Canvas(flattened).apply {
                drawColor(Color.WHITE)
                drawBitmap(photo, 0f, 0f, null)
            }
            val output = ByteArrayOutputStream()
            for (quality in listOf(88, 76, 62, 47)) {
                output.reset()
                check(flattened.compress(Bitmap.CompressFormat.JPEG, quality, output))
                if (output.size() <= MAX_CHAT_IMAGE_BYTES) return@withOrientedPhoto ChatImage.fromJpeg(output.toByteArray())
            }
            throw IllegalArgumentException("Image is too large after resizing")
        } finally {
            flattened.recycle()
        }
    }

internal fun decodeChatImage(image: ChatImage): ImageBitmap? = decodeChatThumbnail(image, MAX_CHAT_IMAGE_EDGE)

internal fun decodeChatThumbnail(image: ChatImage, edge: Int): ImageBitmap? {
    val bytes = image.jpeg()
    return decodeSampledPortrait(edge) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, it) }
}

private fun <T> withOrientedPhoto(bytes: ByteArray, maxEdge: Int, use: (Bitmap) -> T): T {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    val jpeg = options.outMimeType == "image/jpeg"
    require(jpeg || options.outMimeType == "image/png")
    options.inSampleSize = requireNotNull(avatarSampleSize(options.outWidth, options.outHeight, maxEdge))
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
            return use(oriented)
        } finally {
            if (oriented !== bitmap) oriented.recycle()
        }
    } finally {
        bitmap.recycle()
    }
}
