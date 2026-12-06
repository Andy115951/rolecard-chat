package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

enum class CardFormat(val extension: String) {
    Json("json"),
    Png("png"),
    Charx("charx"),
}

internal object Charx {
    private const val METADATA = "card.json"
    private const val MAX_ENTRIES = 512
    private const val MAX_EXPANDED_BYTES = 48 * 1024 * 1024
    private const val PORTRAIT_PATH_STEM = "assets/icon/images/nicecard-portrait-"
    private const val ASSET_URI_PREFIX = "embeded://"

    fun hasSignature(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4b.toByte() &&
            bytes[2] == 3.toByte() && bytes[3] == 4.toByte()

    fun metadata(bytes: ByteArray, limit: Int): ByteArray = withArchive(bytes) { zip, _ ->
        zip.readEntry(requireNotNull(zip.getEntry(METADATA)), limit)
    }

    fun portrait(bytes: ByteArray, metadataLimit: Int): ByteArray? = withArchive(bytes) { zip, _ ->
        val card = zip.readEntry(requireNotNull(zip.getEntry(METADATA)), metadataLimit)
        val assets = JSONObject(card.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF"))
            .getJSONObject("data").optJSONArray("assets") ?: return@withArchive null
        val mainIcon = (0 until assets.length()).asSequence().mapNotNull(assets::optJSONObject)
            .firstOrNull { it.opt("type") == "icon" && it.opt("name") == "main" }
        val uri = mainIcon?.opt("uri") as? String ?: return@withArchive null
        if (!uri.startsWith(ASSET_URI_PREFIX)) return@withArchive null
        val entry = zip.getEntry(uri.removePrefix(ASSET_URI_PREFIX)) ?: return@withArchive null
        if (entry.isDirectory || entry.size !in 1L..CharacterCards.MAX_PORTRAIT_BYTES.toLong()) return@withArchive null
        zip.readEntry(entry, CharacterCards.MAX_PORTRAIT_BYTES)
    }

    fun replaceMetadata(bytes: ByteArray, updated: ByteArray): ByteArray = withArchive(bytes) { zip, entries ->
        rewriteArchive(bytes.size, zip, entries, mapOf(METADATA to updated))
    }

    fun replacePortrait(bytes: ByteArray, image: ByteArray, metadataLimit: Int): ByteArray =
        withArchive(bytes) { zip, entries ->
            val original = zip.readEntry(requireNotNull(zip.getEntry(METADATA)), metadataLimit)
            val root = JSONObject(original.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF"))
            val data = root.getJSONObject("data")
            val assets = if (data.isNull("assets")) JSONArray().also { data.put("assets", it) }
            else data.getJSONArray("assets")
            val assetRecords = (0 until assets.length()).mapNotNull(assets::optJSONObject)
            val main = assetRecords.firstOrNull { it.opt("type") == "icon" && it.opt("name") == "main" }
            val stored = main?.optString("uri")?.takeIf { it.startsWith(ASSET_URI_PREFIX + PORTRAIT_PATH_STEM) }
                ?.takeIf { uri -> assetRecords.count { it.opt("uri") == uri } == 1 }
                ?.removePrefix(ASSET_URI_PREFIX)
                ?.takeIf { candidate -> candidate.endsWith(".png") && zip.getEntry(candidate)?.isDirectory == false }
            val path = stored ?: generateSequence(1) { it + 1 }
                .map { "$PORTRAIT_PATH_STEM$it.png" }.first { zip.getEntry(it) == null }
            val icon = main ?: JSONObject().put("name", "main").put("type", "icon").also { assets.put(it) }
            icon.put("uri", ASSET_URI_PREFIX + path).put("ext", "png")
            val updated = root.toString().encodeToByteArray().also { require(it.size <= metadataLimit) }
            rewriteArchive(bytes.size, zip, entries, mapOf(METADATA to updated, path to image))
        }

    private fun rewriteArchive(
        originalSize: Int,
        zip: ZipFile,
        entries: List<ZipEntry>,
        replacements: Map<String, ByteArray>,
    ): ByteArray {
        val additions = replacements.filterKeys { zip.getEntry(it) == null }
        require(entries.size + additions.size <= MAX_ENTRIES)
        require(entries.sumOf { replacements[it.name]?.size?.toLong() ?: it.size } +
            additions.values.sumOf { it.size.toLong() } <= MAX_EXPANDED_BYTES)
        val output = ByteArrayOutputStream(originalSize)
        ZipOutputStream(output).use { destination ->
            zip.comment?.let(destination::setComment)
            for (source in entries) {
                val entry = ZipEntry(source.name).apply {
                    source.comment?.let { comment = it }
                    if (source.time >= 0) time = source.time
                }
                destination.putNextEntry(entry)
                val content = replacements[source.name] ?: zip.readEntry(source, source.size.toInt())
                destination.write(content)
                destination.closeEntry()
            }
            for ((name, content) in additions) {
                destination.putNextEntry(ZipEntry(name))
                destination.write(content)
                destination.closeEntry()
            }
        }
        return output.toByteArray().also { require(it.size <= CharacterCards.MAX_FILE_BYTES) }
    }

    private fun <T> withArchive(bytes: ByteArray, use: (ZipFile, List<ZipEntry>) -> T): T {
        require(hasSignature(bytes) && bytes.size <= CharacterCards.MAX_FILE_BYTES)
        val file = Files.createTempFile("nicecard-charx-", ".zip")
        try {
            Files.write(file, bytes)
            return ZipFile(file.toFile()).use { zip ->
                require(zip.size() in 1..MAX_ENTRIES)
                val entries = zip.entries().asSequence().toList()
                var total = 0L
                val names = HashSet<String>()
                for (entry in entries) {
                    val segments = entry.name.removeSuffix("/").split('/')
                    require(segments.all { it.isNotEmpty() && it != "." && it != ".." })
                    require(entry.name.none { it == '\\' || it.isISOControl() } && names.add(entry.name))
                    require(entry.size in 0L..(MAX_EXPANDED_BYTES - total))
                    total += entry.size
                }
                require(METADATA in names)
                use(zip, entries)
            }
        } finally {
            Files.deleteIfExists(file)
        }
    }

    private fun ZipFile.readEntry(entry: ZipEntry, limit: Int): ByteArray {
        require(entry.size in 0L..limit.toLong())
        val bytes = getInputStream(entry).use { it.readBounded(limit) }
        val crc = CRC32().apply { update(bytes) }
        require(bytes.size.toLong() == entry.size && crc.value == entry.crc)
        return bytes
    }
}
