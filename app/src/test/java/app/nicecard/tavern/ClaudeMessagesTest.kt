package app.nicecard.tavern

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class ClaudeMessagesTest {
    private val preset = ModelPreset.Anthropic
    private val config = requireNotNull(ModelConnection.parse(preset.address, preset.model, "synthetic-test-key"))
    private val question = ChatTurn("user", "Where is the fictional map?")

    @Test
    fun directClaudeUsesMessagesAndKeepsThePrefixedCompatibilityRoute() {
        assertEquals("https://api.anthropic.com/v1/messages", config.chatUrl.toString())
        assertEquals("https://api.anthropic.com/v1/models", ModelEndpoint(config.address, config.apiKey).modelsUrl.toString())
        assertEquals(preset, ModelPreset.forAddress(config.address.toString()))
        val explicitLegacy = requireNotNull(ModelConnection.parse("${preset.address}/chat/completions", preset.model, config.apiKey))
        assertFalse(explicitLegacy.usesClaudeMessages)
        assertEquals("${preset.address}/chat/completions", explicitLegacy.chatUrl.toString())
        val otherHost = requireNotNull(ModelConnection.parse("https://example.test/v1", preset.model, config.apiKey))
        assertFalse(otherHost.usesClaudeMessages)
    }

    @Test
    fun streamsOnlyVisibleClaudeTextAndUsesTheNativePromptShape() = runBlocking {
        MockWebServer().use { server ->
            val history = listOf(
                ChatTurn("system", "Speak as the fictional archivist."),
                ChatTurn("assistant", "Welcome to the archive."),
                question,
                ChatTurn("system", "The fictional atlas is newly catalogued."),
                ChatTurn("assistant", "I checked the catalogue."),
                ChatTurn("user", "Can I see it?"),
            )
            server.enqueue(events(
                """{"type":"content_block_start","content_block":{"type":"thinking","thinking":""}}""",
                """{"type":"content_block_delta","delta":{"type":"thinking_delta","thinking":"Fictional reasoning"}}""",
                """{"type":"ping"}""",
                """{"type":"content_block_delta","delta":{"type":"text_delta","text":"It is "}}""",
                """{"type":"content_block_delta","delta":{"type":"text_delta","text":"on the desk."}}""",
                """{"type":"message_delta","delta":{"stop_reason":"end_turn"}}""",
                """{"type":"message_stop"}""",
            ))
            val model = localClaude(server)
            val updates = model.replyUpdates(
                config, history, GenerationSettings(temperature = 1.2, maxOutputTokens = 700, deepSeekThinking = DeepSeekThinking.Enabled),
            ).toList()
            assertEquals(listOf(ReplyUpdate.Thinking, ReplyUpdate.Text("It is "), ReplyUpdate.Text("on the desk.")), updates)
            val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            assertEquals("/v1/messages", request.path)
            assertEquals("synthetic-test-key", request.getHeader("x-api-key"))
            assertEquals("2026-10-21", request.getHeader("anthropic-version"))
            assertNull(request.getHeader("Authorization"))
            val payload = JSONObject(request.body.readUtf8())
            assertEquals("Speak as the fictional archivist.", payload.getString("system"))
            assertEquals(700, payload.getInt("max_tokens"))
            assertFalse(payload.has("temperature"))
            assertFalse(payload.has("thinking"))
            val turns = payload.getJSONArray("messages")
            assertEquals("Begin the conversation.", turns.getJSONObject(0).getString("content"))
            assertEquals("system", turns.getJSONObject(3).getString("role"))
            assertEquals("The fictional atlas is newly catalogued.", turns.getJSONObject(3).getString("content"))
            assertEquals("user", turns.getJSONObject(turns.length() - 1).getString("role"))
        }
    }

    @Test
    fun adaptsPositionedSystemTextForEarlierClaudeModelsAndUsesAnOutputLimit() = runBlocking {
        MockWebServer().use { server ->
            val older = ModelConnection(config.address, "claude-haiku-4-5", config.apiKey)
            server.enqueue(completeText("Yes."))
            val turns = listOf(
                ChatTurn("system", "Speak as the fictional archivist."),
                question, ChatTurn("system", "The map has been found."),
                ChatTurn("assistant", "I know where it is."),
            )
            assertEquals(listOf("Yes."), localClaude(server).reply(older, turns).toList())
            val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            val payload = JSONObject(request.body.readUtf8())
            assertEquals("Speak as the fictional archivist.\n\nThe map has been found.", payload.getString("system"))
            assertEquals(CLAUDE_DEFAULT_MAX_OUTPUT_TOKENS, payload.getInt("max_tokens"))
            val messages = payload.getJSONArray("messages")
            assertEquals(3, messages.length())
            assertEquals("Respond to the conversation.", messages.getJSONObject(2).getString("content"))
        }
    }

    @Test
    fun discoversMultipleClaudeModelPagesWithoutSendingChat() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"data":[{"id":"second"},{"id":"first"}],"has_more":true,"last_id":"fixture/next"}"""))
            server.enqueue(MockResponse().setBody("""{"data":[{"id":"second"},{"id":"third"}],"has_more":false}"""))
            val client = localClaude(server)
            val endpoint = ModelEndpoint(config.address, config.apiKey)
            assertEquals(ModelCatalog.Listed(listOf("first", "second", "third")), client.listModels(endpoint))
            val first = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            val next = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            assertEquals("GET", first.method)
            assertEquals("/v1/models", first.requestUrl?.encodedPath)
            assertEquals("1000", first.requestUrl?.queryParameter("limit"))
            assertEquals("fixture/next", next.requestUrl?.queryParameter("after_id"))
            assertEquals("synthetic-test-key", next.getHeader("x-api-key"))
            assertNull(next.getHeader("Authorization"))
            assertEquals(0L, next.bodySize)
        }
    }

    @Test
    fun validatesCompletedClaudeRepliesAndKeepsTextFromInterruptedStreams() = runBlocking<Unit> {
        MockWebServer().use { server ->
            val client = localClaude(server)
            server.enqueue(completeText("OK"))
            assertEquals(ConnectionTest.Passed, client.testConnection(config))
            val test = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            assertEquals(1024, JSONObject(test.body.readUtf8()).getInt("max_tokens"))

            server.enqueue(MockResponse().setResponseCode(401))
            assertEquals(ConnectionTest.AccessDenied, client.testConnection(config))
            server.enqueue(events(
                """{"type":"message_delta","delta":{"stop_reason":"max_tokens"}}""",
                """{"type":"message_stop"}""",
            ))
            val exhausted = assertThrows(ModelError::class.java) { runBlocking { client.reply(config, listOf(question)).toList() } }
            assertEquals("output_limit", exhausted.reason)

            val partial = """{"type":"content_block_delta","delta":{"type":"text_delta","text":"It is near"}}"""
            for (response in listOf(
                events(partial),
                events(partial, """{"type":"""),
                events(partial, """{"type":"error","error":{"type":"overloaded_error"}}"""),
            )) {
                server.enqueue(response)
                val received = mutableListOf<String>()
                val interrupted = assertThrows(ModelError::class.java) {
                    runBlocking { client.reply(config, listOf(question)).toList(received) }
                }
                assertEquals(listOf("It is near"), received)
                assertTrue(interrupted.canSavePartialReply)
            }
        }
    }

    @Test
    fun countsCachedInputAndTheFinalCumulativeOutput() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(events(
                """{"type":"message_start","message":{"usage":{"input_tokens":8,"cache_creation_input_tokens":12,"cache_read_input_tokens":5,"output_tokens":1}}}""",
                """{"type":"content_block_delta","delta":{"type":"text_delta","text":"The fictional atlas is on the desk."}}""",
                """{"type":"message_delta","delta":{},"usage":{"output_tokens":2}}""",
                """{"type":"message_delta","delta":{"stop_reason":"end_turn"},"usage":{"output_tokens":7}}""",
                """{"type":"message_stop"}""",
            ))
            val config = requireNotNull(ModelConnection.parse(ModelPreset.Anthropic.address, "fixture-model", "synthetic-test-key"))
            val turns = listOf(ChatTurn("user", "Where is the atlas?"))
            assertEquals(
                listOf(ReplyUpdate.Text("The fictional atlas is on the desk."), ReplyUpdate.Usage(TokenUsage(25, 7, 32))),
                localClaude(server).replyUpdates(config, turns).toList(),
            )
        }
    }

    private fun localClaude(server: MockWebServer): ModelClient =
        ModelClient(OkHttpClient.Builder().followRedirects(false).addInterceptor { chain ->
            val request = chain.request()
            check(request.url.host == "api.anthropic.com" && request.url.isHttps)
            val local = server.url(request.url.encodedPath).newBuilder().encodedQuery(request.url.encodedQuery).build()
            chain.proceed(request.newBuilder().url(local).build())
        }.build())

    private fun completeText(text: String): MockResponse = events(
        """{"type":"content_block_delta","delta":{"type":"text_delta","text":${JSONObject.quote(text)}}}""",
        """{"type":"message_delta","delta":{"stop_reason":"end_turn"}}""",
        """{"type":"message_stop"}""",
    )

    private fun events(vararg json: String): MockResponse =
        MockResponse().addHeader("Content-Type", "text/event-stream")
            .setBody(json.joinToString("") { "data: $it\n\n" })
}
