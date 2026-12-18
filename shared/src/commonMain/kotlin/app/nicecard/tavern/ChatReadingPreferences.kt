package app.nicecard.tavern

enum class ChatTextSize(val scale: Float) {
    Default(1f), Large(1.125f), ExtraLarge(1.25f),
}

enum class ChatLineSpacing(val scale: Float) {
    Standard(1f), Roomy(1.2f),
}

data class ChatReadingPreferences(
    val size: ChatTextSize = ChatTextSize.Default,
    val spacing: ChatLineSpacing = ChatLineSpacing.Standard,
) {
    fun encode(): String = "${size.name}:${spacing.name}"

    companion object {
        fun decode(value: String?): ChatReadingPreferences {
            val parts = value.orEmpty().split(':', limit = 2)
            return ChatReadingPreferences(
                size = ChatTextSize.entries.firstOrNull { it.name == parts.first() } ?: ChatTextSize.Default,
                spacing = ChatLineSpacing.entries.firstOrNull { it.name == parts.getOrNull(1) }
                    ?: ChatLineSpacing.Standard,
            )
        }
    }
}
