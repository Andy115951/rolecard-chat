package app.nicecard.tavern

import kotlin.io.encoding.Base64

const val MAX_CHAT_IMAGE_SOURCE_BYTES = 20 * 1024 * 1024
const val MAX_CHAT_IMAGE_EDGE = 1536
const val MAX_CHAT_IMAGE_BYTES = 320 * 1024
const val MAX_CHAT_IMAGE_BASE64_LENGTH = (MAX_CHAT_IMAGE_BYTES + 2) / 3 * 4
const val MAX_CONVERSATION_IMAGE_BYTES = 24 * 1024 * 1024
const val MAX_REQUEST_IMAGES = 4
const val MAX_MESSAGE_IMAGES = MAX_REQUEST_IMAGES

fun encodeChatImageList(images: List<ChatImage>): String {
    require(images.size <= MAX_MESSAGE_IMAGES)
    return images.joinToString(",") { it.base64 }
}

fun decodeChatImageList(encoded: String): List<ChatImage> {
    if (encoded.isEmpty()) return emptyList()
    val parts = encoded.split(',', limit = MAX_MESSAGE_IMAGES + 1)
    require(parts.size <= MAX_MESSAGE_IMAGES)
    return parts.map(ChatImage::fromBase64)
}

/** A locally prepared JPEG. Equality and draft restoration do not depend on a file URI. */
class ChatImage private constructor(val base64: String) {
    val size: Int get() = base64.length / 4 * 3 - base64.takeLast(2).count { it == '=' }

    fun jpeg(): ByteArray = Base64.decode(base64)

    override fun equals(other: Any?): Boolean = other is ChatImage && base64 == other.base64
    override fun hashCode(): Int = base64.hashCode()
    override fun toString(): String = "ChatImage(${size} bytes)"

    companion object {
        const val MIME_TYPE = "image/jpeg"

        fun fromJpeg(bytes: ByteArray): ChatImage {
            require(bytes.size in 4..MAX_CHAT_IMAGE_BYTES)
            require(bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte())
            require(bytes[bytes.lastIndex - 1] == 0xff.toByte() && bytes.last() == 0xd9.toByte())
            return ChatImage(Base64.encode(bytes))
        }

        fun fromBase64(value: String): ChatImage {
            require(value.length <= MAX_CHAT_IMAGE_BASE64_LENGTH)
            return fromJpeg(Base64.decode(value))
        }
    }
}

class ChatImageCapacityExceeded : IllegalArgumentException()

fun checkChatImageCapacity(size: Long) {
    if (size > MAX_CONVERSATION_IMAGE_BYTES) throw ChatImageCapacityExceeded()
}
