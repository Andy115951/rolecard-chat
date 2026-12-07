package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class CharxTest {
    private val portraitPath = "assets/icon/images/main.png"
    private val portrait = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+ogfsAAAAASUVORK5CYII=",
    )
    private val extrasPath = "assets/extra/fixture.dat"
    private val extras = byteArrayOf(31, 7, 5)

    @Test
    fun readsAndEditsThePackagedCardWithoutReplacingItsAssets() {
        val bytes = fixture()
        val card = CharacterCards.read(bytes)
        assertEquals(CardFormat.Charx, CharacterCards.format(bytes))
        assertEquals("Iona", card.name)
        assertEquals(listOf("The archive is open.", "The lantern has gone out."), card.greetings)
        assertArrayEquals(portrait, CharacterCards.portrait(bytes))
        assertSame(bytes, CharacterCards.edit(bytes, card.details))

        val tags = listOf("Archive", "Imaginary map")
        val renamed = CharacterCards.edit(bytes, card.details.copy(name = "Archivist Iona", tags = tags))
        val updated = CharacterCards.editEmbeddedLore(renamed, 0, card.embeddedLore.single().editableDetails().copy(
            content = "The key is in the tower.",
        ))
        val loaded = CharacterCards.read(updated)
        assertEquals("Archivist Iona", loaded.name)
        assertEquals(tags, loaded.tags)
        assertEquals("The key is in the tower.", loaded.lore.single().content)
        assertEquals(listOf("gate"), loaded.lore.single().keywords)
        val lore = WorldInfoEntryDetails(
            "Lantern", listOf("lantern"), "A lantern lights the stairs.", true, false,
            WorldInfoEntryRules(matching = WorldInfoMatching(wholeWords = true, scanDepth = 1)),
        )
        val added = CharacterCards.addEmbeddedLore(updated, lore)
        assertEquals(lore, CharacterCards.read(added).embeddedLore.last().editableDetails())
        val removed = CharacterCards.removeEmbeddedLore(added, 0)
        assertEquals(lore, CharacterCards.read(removed).embeddedLore.single().editableDetails())
        val files = entries(removed)
        assertArrayEquals(portrait, files.getValue(portraitPath))
        assertArrayEquals(extras, files.getValue(extrasPath))
        assertEquals("retained", JSONObject(files.getValue("card.json").decodeToString()).getString("fixtureField"))
        assertEquals("The key is under the map.", CharacterCards.read(bytes).lore.single().content)
    }

    @Test
    fun setsMainPortraitInCharxWhileKeepingTheOtherResources() {
        val local = fixture()
        val files = entries(local)
        val remote = archive(
            "card.json" to metadata("https://example.test/portrait.png").encodeToByteArray(),
            extrasPath to extras,
        )
        val photo = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+ogfsAAAAASUVORK5CYII=",
        )
        for (source in listOf(local, remote)) {
            val updated = CharacterCards.withPortrait(source, photo)
            val changed = entries(updated)
            assertEquals(CardFormat.Charx, CharacterCards.format(updated))
            assertEquals(CharacterCards.read(source), CharacterCards.read(updated))
            assertArrayEquals(photo, CharacterCards.portrait(updated))
            assertArrayEquals(extras, changed.getValue(extrasPath))
            assertEquals(entries(source).keys + "assets/icon/images/nicecard-portrait-1.png", changed.keys)
            val replaced = CharacterCards.withPortrait(updated, photo)
            assertEquals(changed.keys, entries(replaced).keys)
            if (portraitPath in changed) assertArrayEquals(files.getValue(portraitPath), changed.getValue(portraitPath))
        }
    }

    @Test
    fun roundTripsTheUneditedPackageThroughBothBackupFormats() = runBlocking {
        val bytes = fixture()
        val turn = ChatTurn("user", "Do you have the key?")
        val backup = ChatBackup(
            bytes, listOf(turn), title = "The archive", memory = "The archive opens at night.",
            worldInfo = WorldInfo.create("City map"),
        )
        val chatZip = ByteArrayOutputStream().also { ChatBackups.write(it, backup) }.toByteArray()
        val files = entries(chatZip)
        assertArrayEquals(bytes, files.getValue("card.charx"))
        assertEquals(7, JSONObject(files.getValue("conversation.json").decodeToString()).getInt("version"))
        val restored = ChatBackups.read(chatZip.inputStream())
        assertArrayEquals(bytes, restored.originalCard)
        assertEquals(listOf(turn), restored.turns)
        assertEquals("", restored.userPersona)
        assertEquals(backup.memory, restored.memory)
        assertArrayEquals(backup.worldInfo?.original, restored.worldInfo?.original)

        val output = ByteArrayOutputStream()
        val withPersona = backup.copy(userPersona = "A fictional courier")
        ChatLibrary.write(output, listOf(LibraryChat(1, false)), 1, cardAt = { bytes }) { withPersona }
        val library = ChatLibrary.read(output.toByteArray().inputStream(), restoreCard = { restoredCard, favorite ->
            assertArrayEquals(bytes, restoredCard)
            assertFalse(favorite)
        }) { _, _, chat ->
            assertArrayEquals(bytes, chat.originalCard)
            assertEquals(withPersona.userPersona, chat.userPersona)
        }
        assertEquals(1, library.chatCount)
    }

    @Test
    fun rejectsUnexpectedArchiveLayoutsAndLeavesRemoteIconsAsReferences() {
        val metadata = metadata().encodeToByteArray()
        assertThrows(IllegalArgumentException::class.java) {
            CharacterCards.read(archive("folder/card.json" to metadata))
        }
        assertThrows(IllegalArgumentException::class.java) {
            CharacterCards.read(archive("card.json" to metadata, "../outside.png" to portrait))
        }
        val v2 = """{"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona"}}"""
        assertThrows(IllegalArgumentException::class.java) {
            CharacterCards.read(archive("card.json" to v2.encodeToByteArray()))
        }
        val expanded = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use {
                it.putNextEntry(ZipEntry("card.json"))
                it.write(metadata)
                it.closeEntry()
                it.putNextEntry(ZipEntry("assets/extra/large.dat"))
                val chunk = ByteArray(1024 * 1024)
                repeat(49) { _ -> it.write(chunk) }
                it.closeEntry()
            }
        }.toByteArray()
        assertThrows(IllegalArgumentException::class.java) { CharacterCards.read(expanded) }
        val remote = archive("card.json" to metadata("https://example.test/main.png").encodeToByteArray())
        assertEquals("Iona", CharacterCards.read(remote).name)
        assertNull(CharacterCards.portrait(remote))
    }

    private fun fixture() = archive(
        portraitPath to portrait, "card.json" to metadata().encodeToByteArray(), extrasPath to extras,
    )

    private fun metadata(uri: String = "embeded://$portraitPath"): String = """
        {
          "spec":"chara_card_v3","spec_version":"3.0","fixtureField":"retained",
          "data":{"name":"Iona","description":"A fictional archivist.","first_mes":"The archive is open.",
            "alternate_greetings":["The lantern has gone out."],
            "assets":[{"type":"icon","uri":"$uri","name":"main","ext":"png"}],
            "character_book":{"entries":[{"keys":["gate"],"content":"The key is under the map."}]}
          }
        }
    """.trimIndent()

    private fun archive(vararg files: Pair<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { bytes ->
        ZipOutputStream(bytes).use { zip ->
            for ((name, contents) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(contents)
                zip.closeEntry()
            }
        }
    }.toByteArray()

    private fun entries(bytes: ByteArray): Map<String, ByteArray> = buildMap {
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                put(entry.name, zip.readBytes())
            }
        }
    }
}
