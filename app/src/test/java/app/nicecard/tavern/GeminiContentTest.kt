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

class GeminiContentTest {
    private val preset = ModelPreset.Gemini
    private val config = requireNotNull(ModelConnection.parse(preset.address, preset.model, "synthetic-gemini-key"))
    private val question = ChatTurn("user", "Where is the fictional atlas?")

    @Test
    fun selectsTheNativeProtocolAndValidatesModelResources() {
        val route = "${preset.address}/models/${preset.model}:streamGenerateContent?alt=sse"
        assertEquals(route, config.chatUrl.toString())
        assertEquals(preset, ModelPreset.forAddress(config.address.toString()))
        val resource = requireNotNull(ModelConnection.parse(preset.address, "models/${preset.model}", config.apiKey))
        assertEquals(route, resource.chatUrl.toString())
        assertEquals(
            ConnectionInputError.ModelFormat,
            ModelConnection.inputError(preset.address, "models/extra/path?alt=sse", config.apiKey),
        )
        val compatible = requireNotNull(ModelConnection.parse("${preset.address}/openai", preset.model, config.apiKey))
        assertFalse(compatible.usesGeminiContent)
        assertEquals("${preset.address}/openai/chat/completions", compatible.chatUrl.toString())
    }

    @Test
    fun streamsOnlyVisibleTextFromTheNativeEndpointAndSendsThePreparedContext() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(events(
                """{"candidates":[{"content":{"parts":[{"thought":true,"text":"Fictional thinking"}]}}]}""",
                """{"candidates":[{"content":{"parts":[{"text":"On "},{"text":"the shelf."}]}}]}""",
                """{"candidates":[{"finishReason":"STOP"}],"usageMetadata":{"candidatesTokenCount":5}}""",
            ))
            val turns = listOf(
                ChatTurn("system", "Speak as the fictional archivist."),
                ChatTurn("assistant", "The archive is open."),
                question,
                ChatTurn("system", "The atlas was catalogued today."),
                ChatTurn("user", "Could you show it to me?"),
            )
            val updates = localGemini(server).replyUpdates(
                config, turns,
                GenerationSettings(temperature = 1.4, maxOutputTokens = 700, deepSeekThinking = DeepSeekThinking.Enabled),
            ).toList()
            assertEquals(
                listOf(ReplyUpdate.Thinking, ReplyUpdate.Text("On "), ReplyUpdate.Text("the shelf."), ReplyUpdate.Usage(TokenUsage(output = 5))),
                updates,
            )
            val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            assertEquals("/v1beta/models/gemini-3.5-flash-lite:streamGenerateContent?alt=sse", request.path)
            assertEquals("synthetic-gemini-key", request.getHeader("x-goog-api-key"))
            assertNull(request.getHeader("Authorization"))
            assertNull(request.requestUrl?.queryParameter("key"))
            val payload = JSONObject(request.body.readUtf8())
            assertEquals(
                "Speak as the fictional archivist.\n\nThe atlas was catalogued today.",
                payload.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text"),
            )
            val generation = payload.getJSONObject("generationConfig")
            assertEquals(700, generation.getInt("maxOutputTokens"))
            assertFalse(generation.has("temperature"))
            assertFalse(generation.has("thinking"))
            val contents = payload.getJSONArray("contents")
            assertEquals(3, contents.length())
            assertEquals("user", contents.getJSONObject(0).getString("role"))
            assertEquals("model", contents.getJSONObject(1).getString("role"))
            assertEquals("user", contents.getJSONObject(2).getString("role"))
            assertEquals(
                "Where is the fictional atlas?\n\nCould you show it to me?",
                contents.getJSONObject(2).getJSONArray("parts").getJSONObject(0).getString("text"),
            )
        }
    }

    @Test
    fun readsGeminiUsageAfterTheFinishEventWithoutCountingCachedInputTwice() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(events(
                """{"candidates":[{"content":{"parts":[{"text":"On the shelf."}]}}]}""",
                """{"candidates":[{"finishReason":"STOP"}]}""",
                """{"usageMetadata":{"promptTokenCount":35,"cachedContentTokenCount":20,"toolUsePromptTokenCount":2,"candidatesTokenCount":8,"thoughtsTokenCount":5,"totalTokenCount":50}}""",
            ))
            assertEquals(
                listOf(ReplyUpdate.Text("On the shelf."), ReplyUpdate.Usage(TokenUsage(37, 13, 50))),
                localGemini(server).replyUpdates(config, listOf(question)).toList(),
            )
            server.enqueue(events(
                """{"candidates":[{"content":{"parts":[{"text":"On the shelf."}]},"finishReason":"STOP"}]}""",
                """{"usageMetadata":""",
            ))
            assertEquals(listOf(ReplyUpdate.Text("On the shelf.")), localGemini(server).replyUpdates(config, listOf(question)).toList())
        }
    }

    @Test
    fun followsModelPagesAndFiltersNonGeneratingModels() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""
                {"models":[
                  {"name":"models/fictional-chat-b","supportedGenerationMethods":["generateContent"]},
                  {"name":"models/fictional-embed","supportedGenerationMethods":["embedContent"]}
                ],"nextPageToken":"cursor+/="}
            """.trimIndent()))
            server.enqueue(MockResponse().setBody("""
                {"models":[
                  {"name":"models/fictional-chat-a","supportedGenerationMethods":["generateContent"]},
                  {"name":"models/fictional-chat-b","supportedGenerationMethods":["generateContent"]}
                ]}
            """.trimIndent()))
            val client = localGemini(server)
            val endpoint = ModelEndpoint(config.address, config.apiKey)
            assertEquals(ModelCatalog.Listed(listOf("fictional-chat-a", "fictional-chat-b")), client.listModels(endpoint))
            val first = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            val next = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            assertEquals("GET", first.method)
            assertEquals("/v1beta/models", first.requestUrl?.encodedPath)
            assertEquals("1000", first.requestUrl?.queryParameter("pageSize"))
            assertEquals("cursor+/=", next.requestUrl?.queryParameter("pageToken"))
            assertNull(next.requestUrl?.queryParameter("key"))
            assertEquals("synthetic-gemini-key", next.getHeader("x-goog-api-key"))
            assertEquals(0L, next.bodySize)
            server.enqueue(MockResponse().setBody("{}"))
            assertEquals(ModelCatalog.Failure.Empty, client.listModels(endpoint))
        }
    }

    @Test
    fun classifiesInvalidKeysAndBlockedRepliesAndPreservesInterruptedText() = runBlocking<Unit> {
        MockWebServer().use { server ->
            val model = localGemini(server)
            server.enqueue(events("""{"candidates":[{"content":{"parts":[{"text":"OK"}]},"finishReason":"STOP"}]}"""))
            assertEquals(ConnectionTest.Passed, model.testConnection(config))
            val probe = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
            assertEquals(1024, probe.getJSONObject("generationConfig").getInt("maxOutputTokens"))

            server.enqueue(MockResponse().setResponseCode(400).setBody("""
                {"error":{"code":400,"status":"INVALID_ARGUMENT","details":[{"reason":"API_KEY_INVALID"}]}}
            """.trimIndent()))
            assertEquals(ConnectionTest.AccessDenied, model.testConnection(config))

            server.enqueue(events("""{"promptFeedback":{"blockReason":"SAFETY"}}"""))
            val blocked = assertThrows(ModelError::class.java) {
                runBlocking { model.reply(config, listOf(question)).toList() }
            }
            assertEquals("gemini_blocked", blocked.reason)
            assertFalse(blocked.canSavePartialReply)

            server.enqueue(events("""{"candidates":[{"finishReason":"MAX_TOKENS"}]}"""))
            val exhausted = assertThrows(ModelError::class.java) {
                runBlocking { model.reply(config, listOf(question)).toList() }
            }
            assertEquals("output_limit", exhausted.reason)

            server.enqueue(events("""{"candidates":[{"content":{"parts":[{"text":"Look on the"}]}}]}"""))
            val received = mutableListOf<String>()
            val interrupted = assertThrows(ModelError::class.java) {
                runBlocking { model.reply(config, listOf(question)).toList(received) }
            }
            assertTrue(interrupted.canSavePartialReply)
            assertEquals(listOf("Look on the"), received)
        }
    }

    private fun localGemini(server: MockWebServer): ModelClient =
        ModelClient(OkHttpClient.Builder().followRedirects(false).addInterceptor { chain ->
            val request = chain.request()
            check(request.url.host == "generativelanguage.googleapis.com" && request.url.isHttps)
            val local = server.url(request.url.encodedPath).newBuilder().encodedQuery(request.url.encodedQuery).build()
            chain.proceed(request.newBuilder().url(local).build())
        }.build())

    private fun events(vararg json: String): MockResponse =
        MockResponse().addHeader("Content-Type", "text/event-stream")
            .setBody(json.joinToString("") { "data: $it\n\n" })
}
