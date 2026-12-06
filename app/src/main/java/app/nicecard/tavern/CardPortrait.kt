package app.nicecard.tavern

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.nicecard.tavern.ui.avatarSampleSize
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

private fun decodeSampledPortrait(decode: (BitmapFactory.Options) -> android.graphics.Bitmap?): ImageBitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(options)
    options.inSampleSize = avatarSampleSize(options.outWidth, options.outHeight) ?: return null
    options.inJustDecodeBounds = false
    return decode(options)?.asImageBitmap()
}
