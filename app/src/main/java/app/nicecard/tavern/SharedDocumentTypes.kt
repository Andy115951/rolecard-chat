package app.nicecard.tavern

internal enum class SharedDocumentKind { Card, History }

internal object SharedDocumentTypes {
    private const val PNG = "image/png"
    private const val JSON = "application/json"
    const val BINARY = "application/octet-stream"
    private val historyTypes = setOf(
        "application/zip",
        "application/x-zip-compressed",
        "application/jsonl",
        "application/jsonlines",
        "application/x-jsonlines",
        "application/ndjson",
        "application/x-ndjson",
    )

    fun accepts(mimeType: String): Boolean = mimeType == PNG || mimeType == JSON || mimeType == BINARY || mimeType in historyTypes

    fun kind(mimeType: String, filename: String?): SharedDocumentKind? {
        val extension = filename?.substringAfterLast('.', missingDelimiterValue = "")?.lowercase()
        return when (mimeType) {
            PNG -> SharedDocumentKind.Card
            JSON -> if (extension == "jsonl" || extension == "ndjson") SharedDocumentKind.History else SharedDocumentKind.Card
            BINARY -> when (extension) {
                "png", "json" -> SharedDocumentKind.Card
                "zip", "jsonl", "ndjson" -> SharedDocumentKind.History
                else -> null
            }
            in historyTypes -> SharedDocumentKind.History
            else -> null
        }
    }
}
