package app.nicecard.tavern

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class ModelClientTest {
    @Test
    fun onlyTheSameValidatedEndpointKeepsATypedKeyDuringAddressEdits() {
        assertTrue(ModelEndpoint.sameAddress("https://API.example.test:443/v1", " https://api.example.test/v1 "))
        assertFalse(ModelEndpoint.sameAddress("https://api.example.test/v1", "https://other.example.test/v1"))
        assertFalse(ModelEndpoint.sameAddress("https://api.example.test/v1", "https://api.example.test/other"))
        assertFalse(ModelEndpoint.sameAddress("http://127.0.0.1:11434/v1", "http://127.0.0.1:1234/v1"))
        assertFalse(ModelEndpoint.sameAddress("https://api.example.test/v1?token=example", "https://api.example.test/v1?token=example"))
    }

    @Test
    fun distinguishesExplicitStreamRejectionFromOtherRequestErrors() = runBlocking<Unit> {
        MockWebServer().use { server ->
            val address = server.url("/v1")
            val model = "fictional-archive"
            val turns = listOf(ChatTurn("user", "Describe the fictional archive."))
            val client = ModelClient()
            val responses = listOf(
                Triple(400, """{"error":{"param":"stream","message":"Invalid option."}}""", "stream_unsupported"),
                Triple(422, """{"error":{"message":"Streaming is not supported by this model."}}""", "stream_unsupported"),
                Triple(501, """{"error":{"code":"streaming_not_supported"}}""", "stream_unsupported"),
                Triple(400, """{"error":{"param":"temperature","message":"Invalid option."}}""", "server"),
            )
            for ((status, body, reason) in responses) {
                server.enqueue(MockResponse().setResponseCode(status).setBody(body))
                val streaming = ModelConnection(address, model, "", streamReplies = true)
                val failure = runCatching { client.replyUpdates(streaming, turns).toList() }.exceptionOrNull() as ModelError
                assertEquals(reason, failure.reason)
                if (reason == "stream_unsupported") {
                    assertFalse(failure.canRetryWithoutChanges)
                    assertFalse(failure.canSavePartialReply)
                }
            }
            server.enqueue(MockResponse().setResponseCode(400).setBody(responses.first().second))
            val complete = ModelConnection(address, model, "", streamReplies = false)
            val failure = runCatching { client.replyUpdates(complete, turns).toList() }.exceptionOrNull() as ModelError
            assertEquals("server", failure.reason)
        }
    }

    @Test
    fun distinguishesAnUnavailableModelFromMissingRoutesAndGenerationErrors() = runBlocking<Unit> {
        MockWebServer().use { server ->
            val client = ModelClient()
            val config = ModelConnection(server.url("/v1"), "fixture-model", "")
            val turns = listOf(ChatTurn("user", "Open the fictional archive."))
            val modelUnavailable = """{"error":{"code":"model_not_found"}}"""

            server.enqueue(MockResponse().setResponseCode(404).setBody(modelUnavailable))
            assertEquals(ConnectionTest.ModelUnavailable, client.testConnection(config))
            server.enqueue(MockResponse().setResponseCode(404).setBody("Missing route"))
            assertEquals(ConnectionTest.Endpoint, client.testConnection(config))

            server.enqueue(MockResponse().setResponseCode(400).setBody(modelUnavailable))
            val rejected = runCatching {
                client.replyUpdates(config, turns, GenerationSettings(temperature = 0.5)).toList()
            }.exceptionOrNull() as ModelError
            assertEquals("model_unavailable", rejected.reason)
            assertFalse(rejected.canRetryWithoutChanges)

            server.enqueue(MockResponse().setHeader("Content-Type", "text/event-stream").setBody("data: $modelUnavailable\n\n"))
            assertEquals(ConnectionTest.ModelUnavailable, client.testConnection(config))
        }
    }

    @Test
    fun reportsTheOutputLimitAfterVisibleTextInStreamsAndJsonFallbacks() = runBlocking {
        val text = "A fictional lantern begins to glow"
        val encoded = JSONObject.quote(text)
        val expected = listOf(ReplyUpdate.Text(text), ReplyUpdate.OutputLimitReached)
        for (preset in listOf(ModelPreset.OpenAI, ModelPreset.Anthropic, ModelPreset.Gemini)) {
            MockWebServer().use { server ->
                val connection = requireNotNull(ModelConnection.parse(preset.address, preset.model, "synthetic-test-key"))
                val client = ModelClient(OkHttpClient.Builder().addInterceptor { chain ->
                    val request = chain.request()
                    val url = server.url(request.url.encodedPath).newBuilder().encodedQuery(request.url.encodedQuery).build()
                    chain.proceed(request.newBuilder().url(url).build())
                }.build())
                val turns = listOf(ChatTurn("user", "Describe the fictional garden."))
                val (events, fallback) = when {
                    connection.usesClaudeMessages -> listOf(
                        """{"type":"content_block_delta","delta":{"type":"text_delta","text":$encoded}}""",
                        """{"type":"message_delta","delta":{"stop_reason":"max_tokens"}}""",
                        """{"type":"message_stop"}""",
                    ) to """{"content":[{"type":"text","text":$encoded}],"stop_reason":"max_tokens"}"""
                    connection.usesGeminiContent -> listOf(
                        """{"candidates":[{"content":{"parts":[{"text":$encoded}]}}]}""",
                        """{"candidates":[{"finishReason":"MAX_TOKENS"}]}""",
                    ) to """{"candidates":[{"content":{"parts":[{"text":$encoded}]},"finishReason":"CONTINUATION"}]}"""
                    else -> listOf(
                        """{"choices":[{"delta":{"content":$encoded}}]}""",
                        """{"choices":[{"delta":{},"finish_reason":"length"}]}""",
                        "[DONE]",
                    ) to """{"choices":[{"message":{"content":$encoded},"finish_reason":"length"}]}"""
                }
                for ((contentType, body) in listOf(
                    "text/event-stream" to events.joinToString(separator = "") { "data: $it\n\n" },
                    "application/json" to fallback,
                )) {
                    server.enqueue(MockResponse().addHeader("Content-Type", contentType).setBody(body))
                    assertEquals(preset.name, expected, client.replyUpdates(connection, turns).toList())

                    server.enqueue(MockResponse().addHeader("Content-Type", contentType).setBody(body))
                    val kept = mutableListOf<ReplyUpdate>()
                    val limit = runCatching {
                        client.replyUpdates(connection, turns, remainingReplyChars = 12).toList(kept)
                    }.exceptionOrNull() as ModelError
                    assertEquals(preset.name, "reply_text_limit", limit.reason)
                    assertTrue(preset.name, limit.canSavePartialReply)
                    assertEquals(preset.name, listOf(ReplyUpdate.Text(text.take(12))), kept)
                }
            }
        }
    }

    @Test
    fun queuedDeltasReachASlowChatCollectorBeforeTheInterruptionError() = runBlocking<Unit> {
        MockWebServer().use { server ->
            val chunks = listOf("The fictional ", "archive ", "is open.")
            val events = chunks.joinToString("") { chunk ->
                """data: {"choices":[{"delta":{"content":${JSONObject.quote(chunk)}}}]}""" + "\n\n"
            }
            val config = ModelConnection(server.url("/v1"), "fixture-model", "")
            val turns = listOf(ChatTurn("user", "Describe the fictional archive."))
            val received = mutableListOf<ReplyUpdate>()
            server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(events))
            val failure = runCatching {
                withTimeout(5_000) {
                    ModelClient().replyUpdates(config, turns).collect { update ->
                        if (received.isEmpty()) delay(100)
                        received += update
                    }
                }
            }.exceptionOrNull() as ModelError
            assertEquals("stream", failure.reason)
            assertTrue(failure.canSavePartialReply)
            assertEquals(chunks.map { ReplyUpdate.Text(it) }, received)
        }
    }

    @Test
    fun distinguishesContextLimitsFromGenerationSettingsAndKeepsPartialText() = runBlocking<Unit> {
        MockWebServer().use { server ->
            val client = ModelClient(OkHttpClient.Builder().addInterceptor { chain ->
                val request = chain.request()
                val url = server.url(request.url.encodedPath).newBuilder().encodedQuery(request.url.encodedQuery).build()
                chain.proceed(request.newBuilder().url(url).build())
            }.build())
            val turns = listOf(ChatTurn("user", "Describe the fictional observatory."))
            val settings = GenerationSettings(maxOutputTokens = 512)
            val partial = "An imaginary telescope"
            val quoted = JSONObject.quote(partial)
            for (preset in listOf(ModelPreset.OpenAI, ModelPreset.Anthropic, ModelPreset.Gemini)) {
                val config = requireNotNull(ModelConnection.parse(preset.address, preset.model, "synthetic-test-key"))
                val (body, events) = when {
                    config.usesClaudeMessages -> {
                        val error = """{"type":"error","error":{"type":"invalid_request_error","message":"prompt is too long: 5000 tokens"}}"""
                        error to listOf(
                            """{"type":"content_block_delta","delta":{"type":"text_delta","text":$quoted}}""",
                            """{"type":"message_delta","delta":{"stop_reason":"model_context_window_exceeded"}}""",
                            """{"type":"message_stop"}""",
                        )
                    }
                    config.usesGeminiContent -> {
                        val error = """{"error":{"code":400,"status":"INVALID_ARGUMENT","message":"The input token count (5000) exceeds the maximum number of tokens allowed (4096)."}}"""
                        error to listOf("""{"candidates":[{"content":{"parts":[{"text":$quoted}]}}]}""", error)
                    }
                    else -> {
                        val error = """{"error":{"code":"context_length_exceeded","message":"The fictional context is full."}}"""
                        error to listOf("""{"choices":[{"delta":{"content":$quoted}}]}""", error)
                    }
                }
                server.enqueue(MockResponse().setResponseCode(400).setBody(body))
                val rejected = runCatching { client.replyUpdates(config, turns, settings).toList() }.exceptionOrNull() as ModelError
                assertEquals(preset.name, "context_length", rejected.reason)
                assertFalse(rejected.canSavePartialReply)

                server.enqueue(MockResponse().setResponseCode(400)
                    .setBody("""{"error":{"message":"An unsupported generation option was provided."}}"""))
                val invalid = runCatching { client.replyUpdates(config, turns, settings).toList() }.exceptionOrNull() as ModelError
                assertEquals(preset.name, "generation_settings", invalid.reason)

                server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream")
                    .setBody(events.joinToString(separator = "") { "data: $it\n\n" }))
                val received = mutableListOf<ReplyUpdate>()
                val interrupted = runCatching { client.replyUpdates(config, turns, settings).toList(received) }.exceptionOrNull() as ModelError
                assertEquals(preset.name, "context_length", interrupted.reason)
                assertTrue(interrupted.canSavePartialReply)
                assertEquals(listOf(ReplyUpdate.Text(partial)), received)
            }
        }
    }

    @Test
    fun readsOpenAiUsageWithoutRequiringCompatibleServersToAcceptStreamOptions() = runBlocking {
        MockWebServer().use { server ->
            val model = ModelClient(OkHttpClient.Builder().addInterceptor { chain ->
                val request = chain.request()
                chain.proceed(request.newBuilder().url(server.url(request.url.encodedPath)).build())
            }.build())
            val official = requireNotNull(ModelConnection.parse(ModelPreset.OpenAI.address, "fixture-model", "synthetic-test-key"))
            val compatible = requireNotNull(ModelConnection.parse("https://model.example.test/v1", "fixture-model", "synthetic-test-key"))
            val turns = listOf(ChatTurn("user", "What is growing in the fictional garden?"))

            fun streamedReply() = MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                listOf(
                    """{"choices":[{"delta":{"content":"A rose."}}],"usage":null}""",
                    """{"choices":[{"finish_reason":"stop"}]}""",
                    """{"choices":[],"usage":{"prompt_tokens":37,"completion_tokens":13,"total_tokens":50}}""",
                    "[DONE]",
                ).joinToString("") { "data: $it\n\n" },
            )

            fun requestBody() = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
            val expected = listOf(ReplyUpdate.Text("A rose."), ReplyUpdate.Usage(TokenUsage(37, 13, 50)))
            server.enqueue(streamedReply())
            assertEquals(expected, model.replyUpdates(official, turns).toList())
            assertTrue(requestBody().getJSONObject("stream_options").getBoolean("include_usage"))

            server.enqueue(streamedReply())
            assertEquals(expected, model.replyUpdates(compatible, turns).toList())
            assertFalse(requestBody().has("stream_options"))

            server.enqueue(streamedReply())
            assertEquals(listOf("A rose."), model.reply(official, turns).toList())
            assertFalse(requestBody().has("stream_options"))

            server.enqueue(MockResponse().addHeader("Content-Type", "application/json").setBody(
                """{"choices":[{"message":{"content":"A rose."}}],"usage":{"prompt_tokens":"37","completion_tokens":-1,"total_tokens":0}}""",
            ))
            assertEquals(
                listOf(ReplyUpdate.Text("A rose."), ReplyUpdate.Usage(TokenUsage(total = 0))),
                model.replyUpdates(compatible, turns).toList(),
            )
        }
    }

    @Test
    fun requestsCompleteRepliesAcrossProvidersAndReadsTheirTokenUsage() = runBlocking {
        val turns = listOf(ChatTurn("user", "Describe the fictional atlas."))
        val sampling = AdvancedSampling(topP = 0.7, frequencyPenalty = 0.0, presencePenalty = -0.3)
        val settings = GenerationSettings(advancedSampling = sampling)
        val expected = listOf(
            ReplyUpdate.Text("The atlas is open."),
            ReplyUpdate.OutputLimitReached,
            ReplyUpdate.Usage(TokenUsage(37, 13, 50)),
        )
        for (preset in listOf(ModelPreset.OpenAI, ModelPreset.Anthropic, ModelPreset.Gemini)) {
            MockWebServer().use { server ->
                val profile = requireNotNull(ModelConnection.parse(preset.address, preset.model, "synthetic-test-key", streamReplies = false))
                val model = ModelClient(OkHttpClient.Builder().addInterceptor { chain ->
                    val request = chain.request()
                    val url = server.url(request.url.encodedPath).newBuilder().encodedQuery(request.url.encodedQuery).build()
                    chain.proceed(request.newBuilder().url(url).build())
                }.build())
                val response = when (preset) {
                    ModelPreset.Anthropic ->
                        """{"content":[{"type":"text","text":"The atlas is open."}],"stop_reason":"max_tokens","usage":{"input_tokens":37,"output_tokens":13}}"""
                    ModelPreset.Gemini ->
                        """{"candidates":[{"content":{"parts":[{"text":"The atlas is open."}]},"finishReason":"MAX_TOKENS"}],"usageMetadata":{"promptTokenCount":37,"candidatesTokenCount":13,"totalTokenCount":50}}"""
                    else ->
                        """{"choices":[{"message":{"content":"The atlas is open."},"finish_reason":"length"}],"usage":{"prompt_tokens":37,"completion_tokens":13,"total_tokens":50}}"""
                }
                server.enqueue(MockResponse().addHeader("Content-Type", "application/json").setBody(response))
                assertEquals(preset.name, expected, model.replyUpdates(profile, turns, settings).toList())
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                val payload = JSONObject(request.body.readUtf8())
                assertEquals("application/json", request.getHeader("Accept"))
                assertFalse(payload.has("stream_options"))
                if (preset == ModelPreset.OpenAI) {
                    assertEquals(sampling.topP, payload.getDouble("top_p"))
                    assertEquals(sampling.frequencyPenalty, payload.getDouble("frequency_penalty"))
                    assertEquals(sampling.presencePenalty, payload.getDouble("presence_penalty"))
                } else {
                    assertFalse(payload.has("top_p"))
                    assertFalse(payload.has("frequency_penalty"))
                    assertFalse(payload.has("presence_penalty"))
                }
                if (preset == ModelPreset.Gemini) {
                    assertEquals("/v1beta/models/${preset.model}:generateContent", request.path)
                    assertNull(request.requestUrl?.queryParameter("alt"))
                    assertFalse(payload.has("stream"))
                    assertFalse(payload.has("generationConfig"))
                } else {
                    assertFalse(payload.getBoolean("stream"))
                }
            }
        }
    }

    @Test
    fun acceptsLongJsonRepliesWithoutRequiringTheServiceToLabelTheContentType() = runBlocking {
        MockWebServer().use { server ->
            val reply = "虚构图书馆".repeat(18_000)
            val json = """{"choices":[{"message":{"content":"$reply"},"finish_reason":"stop"}]}"""
            assertTrue(json.encodeToByteArray().size > 256 * 1024)
            server.enqueue(MockResponse().addHeader("Content-Type", "text/plain").setBody(json))
            val profile = requireNotNull(ModelConnection.parse(server.url("/v1").toString(), "fixture-model", "", streamReplies = false))
            val turns = listOf(ChatTurn("user", "Describe the fictional library."))
            assertEquals(listOf(ReplyUpdate.Text(reply)), ModelClient().replyUpdates(profile, turns).toList())
        }
    }

    @Test
    fun chatKeepsACompleteCharacterAtTheCutoffWhileDraftingStillRejectsOversizedText() = runBlocking<Unit> {
        MockWebServer().use { server ->
            val config = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
            val turns = listOf(ChatTurn("user", "Describe the fictional moon."))
            val client = ModelClient()
            for ((first, second) in listOf("A " to "🌙 shines.", """A \ud83c""" to """\udf19 shines.""")) {
                val events = listOf(first, second).joinToString("") {
                    """data: {"choices":[{"delta":{"content":"$it"}}]}""" + "\n\n"
                }
                server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(events))
                val updates = mutableListOf<ReplyUpdate>()
                val localLimit = runCatching {
                    client.replyUpdates(config, turns, remainingReplyChars = 3).toList(updates)
                }.exceptionOrNull() as ModelError
                assertEquals("reply_text_limit", localLimit.reason)
                assertEquals(listOf(ReplyUpdate.Text("A ")), updates)
            }

            val text = "x".repeat(128_001)
            val document = """{"choices":[{"message":{"content":"$text"},"finish_reason":"stop"}]}"""
            server.enqueue(MockResponse().addHeader("Content-Type", "application/json").setBody(document))
            val strict = runCatching { client.reply(config, turns).toList() }.exceptionOrNull() as ModelError
            assertEquals("stream", strict.reason)
            assertFalse(strict.canSavePartialReply)

            server.enqueue(MockResponse().addHeader("Content-Type", "application/json").setBody(document))
            val kept = mutableListOf<ReplyUpdate>()
            val defaultChatLimit = runCatching { client.replyUpdates(config, turns).toList(kept) }.exceptionOrNull() as ModelError
            assertEquals("reply_text_limit", defaultChatLimit.reason)
            assertEquals(listOf(ReplyUpdate.Text(text.dropLast(1))), kept)
        }
    }

    @Test
    fun cancelsACompleteReplyBeforeAnyResponseArrives() = runBlocking<Unit> {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
            val profile = requireNotNull(ModelConnection.parse(server.url("/v1").toString(), "fixture-model", "", streamReplies = false))
            val updates = mutableListOf<ReplyUpdate>()
            val reply = launch {
                ModelClient().replyUpdates(profile, listOf(ChatTurn("user", "Describe the fictional archive."))).toList(updates)
            }
            val request = withContext(Dispatchers.IO) { requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)) }
            assertFalse(JSONObject(request.body.readUtf8()).getBoolean("stream"))
            withTimeout(2_000) { reply.cancelAndJoin() }
            assertTrue(updates.isEmpty())
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun savesReplyModePerModelEvenWhenTheModelsShareAKey() {
        val old = """{"address":"https://api.example.test/v1","model":"fixture-stream","key":"synthetic-key"}"""
        val streaming = requireNotNull(ConnectionProfiles.decode(old.encodeToByteArray()).active)
        assertTrue(streaming.streamReplies)
        val complete = requireNotNull(ModelConnection.parse(
            streaming.address.toString(), "fixture-full", streaming.apiKey, streamReplies = false,
        ))
        assertFalse(requireNotNull(ConnectionProfiles.decode(ConnectionProfiles(listOf(complete)).encode()).active).streamReplies)
        val both = ConnectionProfiles(listOf(streaming, complete))
        val rotatedKey = requireNotNull(ModelConnection.parse(streaming.address.toString(), streaming.model, "synthetic-replacement-key"))
        val reloaded = ConnectionProfiles.decode(both.activate(rotatedKey).encode())
        assertTrue(requireNotNull(reloaded.find(streaming.id)).streamReplies)
        val restored = requireNotNull(reloaded.find(complete.id))
        assertFalse(restored.streamReplies)
        assertEquals(rotatedKey.apiKey, restored.apiKey)
        assertEquals(complete.storageKey, restored.storageKey)
        assertFalse(requireNotNull(reloaded.select(complete.id).active).streamReplies)
    }

    @Test
    fun draftsEditableRecapFromOnlyTheChosenChaptersEligibleText() = runBlocking {
        MockWebServer().use { server ->
            val connection = requireNotNull(ModelConnection.parse(
                server.url("/v1/").toString(), "fixture-recap", "synthetic-key", streamReplies = false,
            ))
            val header = ChatChapter("Fictional crossing")
            val history = listOf(
                ChatTurn("user", "Earlier harbor", chapter = ChatChapter("Harbor")),
                ChatTurn("user", "Fictional bridge crossing", chapter = header),
                ChatTurn("assistant", "The scout follows the pilot.", speakerName = "Rin"),
                ChatTurn("user", "Excluded fictional aside.", excludedFromContext = true),
                ChatTurn("assistant", "The bridge key is still missing."),
                ChatTurn("user", "Later city scene", chapter = ChatChapter("City")),
            )
            fun replyText(value: String) {
                server.enqueue(MockResponse().setBody(
                    """{"choices":[{"message":{"content":${JSONObject.quote(value)}},"finish_reason":"stop"}]}"""
                ))
            }
            val client = ModelClient()
            val reply = """{"events":"They crossed a bridge.","relationships":"The scout followed the pilot.","openThreads":"The bridge key is missing."}"""
            replyText("```json\n$reply\n```")
            val chapter = history.chapterTurns(1)
            val recap = client.draftChapterRecap(connection, chapter, "Mira", "Guide")
            assertEquals(ChapterRecap("They crossed a bridge.", "The scout followed the pilot.", "The bridge key is missing."), recap)
            val request = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
            val transcript = request.getJSONArray("messages").getJSONObject(1).getString("content")
            assertEquals(
                "[Mira] Fictional bridge crossing\n\n[Rin] The scout follows the pilot.\n\n[Guide] The bridge key is still missing.",
                transcript,
            )
            replyText("""{"events":"Wrong shape","relationships":[]}""")
            val badFormat = runCatching { client.draftChapterRecap(connection, chapter, "Mira", "Guide") }.exceptionOrNull()
            assertEquals("chapter_recap_format", (badFormat as? ModelError)?.reason)
            replyText("""{"events":"${"x".repeat(MAX_CHAPTER_NOTE_LENGTH + 1)}","relationships":"","openThreads":""}""")
            val tooLong = runCatching { client.draftChapterRecap(connection, chapter, "Mira", "Guide") }.exceptionOrNull()
            assertEquals("chapter_recap_size", (tooLong as? ModelError)?.reason)
        }
    }

    @Test
    fun boundsAnOversizedChapterMessageAndSkipsEmptyChapters() = runBlocking {
        MockWebServer().use { server ->
            val connection = requireNotNull(ModelConnection.parse(
                server.url("/v1/").toString(), "fixture-recap", "synthetic-key", streamReplies = false,
            ))
            val client = ModelClient()
            val failure = runCatching {
                client.draftChapterRecap(connection, listOf(ChatTurn("user", "An excluded note", excludedFromContext = true)), "", "")
            }.exceptionOrNull()
            assertEquals("chapter_recap_empty", (failure as? ModelError)?.reason)
            assertEquals(0, server.requestCount)
            val reply = """{"events":"A beacon appears.","relationships":"","openThreads":""}"""
            server.enqueue(MockResponse().setBody(
                """{"choices":[{"message":{"content":${JSONObject.quote(reply)}},"finish_reason":"stop"}]}"""
            ))
            val text = "Fictional opening " + "☀️🌊".repeat(10_000) + " FINALBEACON"
            client.draftChapterRecap(connection, listOf(ChatTurn("user", text)), "", "")
            val request = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
            val transcript = request.getJSONArray("messages").getJSONObject(1).getString("content")
            assertTrue(transcript.length <= 24_000)
            assertTrue(transcript.startsWith("[Earlier chapter text omitted]"))
            assertTrue(transcript.endsWith("FINALBEACON"))
            assertFalse("Fictional opening" in transcript)
            assertFalse('�' in transcript)
        }
    }

    @Test
    fun translatesOnlyTheSelectedTextAndRejectsTruncationAcrossProtocols() = runBlocking {
        val original = "**A fictional lantern.**\n\nhttps://example.test/catalog"
        val translated = "**一盏虚构的灯笼。**\n\nhttps://example.test/catalog"
        for (preset in listOf(ModelPreset.OpenAI, ModelPreset.Anthropic, ModelPreset.Gemini)) {
            MockWebServer().use { server ->
                val connection = requireNotNull(ModelConnection.parse(preset.address, preset.model, "synthetic-translation-key"))
                val client = ModelClient(OkHttpClient.Builder().addInterceptor { chain ->
                    val request = chain.request()
                    val local = server.url(request.url.encodedPath).newBuilder().encodedQuery(request.url.encodedQuery).build()
                    chain.proceed(request.newBuilder().url(local).build())
                }.build())

                fun response(truncated: Boolean): MockResponse {
                    val text = JSONObject.quote(translated)
                    val payload = when {
                        connection.usesClaudeMessages -> {
                            val reason = if (truncated) "max_tokens" else "end_turn"
                            """{"content":[{"type":"text","text":$text}],"stop_reason":"$reason"}"""
                        }
                        connection.usesGeminiContent -> {
                            val reason = if (truncated) "MAX_TOKENS" else "STOP"
                            """{"candidates":[{"content":{"parts":[{"text":$text}]},"finishReason":"$reason"}]}"""
                        }
                        else -> {
                            val reason = if (truncated) "length" else "stop"
                            """{"choices":[{"message":{"content":$text},"finish_reason":"$reason"}]}"""
                        }
                    }
                    return MockResponse().addHeader("Content-Type", "application/json").setBody(payload)
                }

                server.enqueue(response(false))
                assertEquals(translated, client.translateMessage(connection, original, Locale.SIMPLIFIED_CHINESE))
                val request = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                when {
                    connection.usesClaudeMessages -> {
                        assertTrue(request.getString("system").contains("Simplified Chinese"))
                        val messages = request.getJSONArray("messages")
                        assertEquals(1, messages.length())
                        assertEquals(original, messages.getJSONObject(0).getString("content"))
                    }
                    connection.usesGeminiContent -> {
                        assertTrue(request.getJSONObject("systemInstruction").toString().contains("Simplified Chinese"))
                        val contents = request.getJSONArray("contents")
                        assertEquals(1, contents.length())
                        assertEquals(original, contents.getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text"))
                    }
                    else -> {
                        val messages = request.getJSONArray("messages")
                        assertEquals(2, messages.length())
                        assertTrue(messages.getJSONObject(0).getString("content").contains("Simplified Chinese"))
                        assertEquals(original, messages.getJSONObject(1).getString("content"))
                    }
                }

                server.enqueue(response(true))
                assertEquals("output_limit", (runCatching {
                    client.translateMessage(connection, original, Locale.SIMPLIFIED_CHINESE)
                }.exceptionOrNull() as? ModelError)?.reason)
            }
        }
    }
    @Test
    fun normalizesServiceUrlsWithoutAcceptingEmbeddedCredentials() {
        val config = requireNotNull(ModelConnection.parse("https://api.example.com/v1/", "fixture-model", "fake-test-key"))
        assertEquals("https://api.example.com/v1/chat/completions", config.chatUrl.toString())
        val full = requireNotNull(ModelConnection.parse(config.chatUrl.toString(), "fixture-model", "fake-test-key"))
        assertEquals(config.chatUrl, full.chatUrl)
        assertNull(ModelConnection.parse("http://api.example.com/v1", "fixture-model", "fake-test-key"))
        assertNull(ModelConnection.parse("https://user:pass@api.example.com/v1", "fixture-model", "fake-test-key"))
        assertNull(ModelConnection.parse("https://api.example.com/v1?mode=test", "fixture-model", "fake-test-key"))
    }

    @Test
    fun providerPresetsResolveToChatEndpointsAndRecognizeSavedAddresses() {
        val routes = mapOf(
            ModelPreset.DeepSeek to "https://api.deepseek.com/chat/completions",
            ModelPreset.OpenAI to "https://api.openai.com/v1/chat/completions",
            ModelPreset.OpenRouter to "https://openrouter.ai/api/v1/chat/completions",
            ModelPreset.SiliconFlow to "https://api.siliconflow.cn/v1/chat/completions",
        )
        routes.forEach { (preset, route) ->
            val config = requireNotNull(ModelConnection.parse(preset.address, preset.model, "fake-test-key"))
            assertEquals(route, config.chatUrl.toString())
            assertEquals(preset, ModelPreset.forAddress(config.address.toString()))
        }
        val custom = requireNotNull(ModelConnection.parse("https://api.example.com/v1", "fixture-model", "fake-test-key"))
        assertEquals(ModelPreset.Custom, ModelPreset.forAddress(custom.address.toString()))
    }

    @Test
    fun blankKeyCanOnlyReuseTheSavedKeyForTheSameAddress() {
        val deepSeek = ModelPreset.DeepSeek
        val saved = requireNotNull(ModelConnection.parse(deepSeek.address, deepSeek.model, "fake-test-key"))
        val same = ModelConnection.parse(deepSeek.address, "deepseek-v4-pro", "", saved)
        assertEquals("fake-test-key", same?.apiKey)
        val other = ModelPreset.OpenRouter
        assertNull(ModelConnection.parse(other.address, other.model, "", saved))
        assertNull(ModelConnection.parse(deepSeek.address + "/other", deepSeek.model, "", saved))
    }

    @Test
    fun checksConnectionFieldsBeforeARequestAndLetsDiscoveryOmitTheModel() {
        val address = "https://api.example.test/v1"
        val saved = requireNotNull(ModelConnection.parse(address, "fixture-model", "fake-key"))

        assertEquals(ConnectionInputError.Address, ModelConnection.inputError("http://api.example.test/v1", "", ""))
        assertEquals(ConnectionInputError.Address, ModelEndpoint.inputError("$address?token=placeholder", "fake-key"))
        assertEquals(ConnectionInputError.ModelRequired, ModelConnection.inputError(address, " ", "", saved))
        assertEquals(ConnectionInputError.ModelTooLong, ModelConnection.inputError(address, "a".repeat(161), "fake-key"))
        assertEquals(ConnectionInputError.KeyRequired, ModelEndpoint.inputError("$address/other", "", saved))
        assertEquals(ConnectionInputError.KeyFormat, ModelEndpoint.inputError(address, "fake key", saved))
        assertEquals(ConnectionInputError.KeyFormat, ModelEndpoint.inputError(address, "a".repeat(2049)))
        assertNull(ModelEndpoint.inputError(address, " ", saved))
        assertEquals("fake-key", requireNotNull(ModelEndpoint.parse(address, " ", saved)).apiKey)
        assertNull(ModelConnection.inputError(address, "fixture-model", " ", saved))
    }

    @Test
    fun listEndpointKeepsTheConfiguredHostPortAndServicePrefix() {
        val base = "https://api.example.com:8443/team/v1"
        val saved = requireNotNull(ModelConnection.parse(base, "fixture-model", "fake-saved-key"))
        val endpoint = requireNotNull(ModelEndpoint.parse(base, "", saved))
        assertEquals("fake-saved-key", endpoint.apiKey)
        assertEquals("$base/models", endpoint.modelsUrl.toString())
        for (address in listOf("$base/", "$base/chat/completions", "$base/chat/completions/")) {
            assertEquals("$base/models", requireNotNull(ModelEndpoint.parse(address, "fake-key")).modelsUrl.toString())
        }
        assertEquals(
            "https://api.deepseek.com/models",
            requireNotNull(ModelEndpoint.parse(ModelPreset.DeepSeek.address, "fake-key")).modelsUrl.toString(),
        )
        assertNull(ModelEndpoint.parse("$base/chat/completions", "", saved))
        assertNull(ModelEndpoint.parse("https://api.example.com/team/v1", "", saved))
        assertNull(ModelEndpoint.parse("http://api.example.com/v1", "fake-key"))
        assertNull(ModelEndpoint.parse("https://api.example.com/v1?mode=private", "fake-key"))
    }

    @Test
    fun acceptsUnauthenticatedLoopbackAddressesAndKeepsOtherHttpAddressesOut() {
        for (address in listOf("http://127.0.0.1:11434/v1", "http://localhost:1234/v1", "http://[::1]:1234/v1")) {
            val profile = requireNotNull(ModelConnection.parse(address, "fixture-model", ""))
            assertEquals(ModelPreset.Local, ModelPreset.forAddress(address))
            assertTrue(ModelEndpoint.isLocalAddress(address))
            assertEquals("$address/chat/completions", profile.chatUrl.toString())
            val decoded = ConnectionProfiles.decode(ConnectionProfiles(listOf(profile)).encode())
            assertEquals(profile.id, decoded.active?.id)
            assertEquals("", decoded.active?.apiKey)
        }
        for (address in listOf(
            "http://localhost.example.test/v1", "http://192.168.0.1/v1", "http://example.test/v1",
            "http://127.0.0.1/v1?option=1", "http://localhost/v1#example", "http://demo@localhost/v1",
        )) {
            assertFalse(ModelEndpoint.isLocalAddress(address))
            assertNull(ModelConnection.parse(address, "fixture-model", "fake-key"))
        }
        assertEquals(ConnectionInputError.KeyRequired, ModelEndpoint.inputError("https://example.test/v1", ""))
    }

    @Test
    fun discoversAndChatsWithAKeylessLocalServerDespiteConfiguredProxy() = runBlocking {
        MockWebServer().use { server ->
            MockWebServer().use { proxy ->
                val transport = OkHttpClient.Builder()
                    .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", proxy.port)))
                    .build()
                val client = ModelClient(transport)
                val address = server.url("/v1").toString()
                server.enqueue(MockResponse().setBody("""{"data":[{"id":"fixture-local"}]}"""))
                server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                    """data: {"choices":[{"delta":{"content":"Fictional local reply."}}]}""" + "\n\ndata: [DONE]\n\n",
                ))
                val endpoint = requireNotNull(ModelEndpoint.parse(address, ""))
                val config = requireNotNull(ModelConnection.parse(address, "fixture-local", ""))
                assertEquals(ModelCatalog.Listed(listOf("fixture-local")), client.listModels(endpoint))
                assertEquals(ConnectionTest.Passed, client.testConnection(config))
                val list = server.takeRequest()
                val chat = server.takeRequest()
                assertEquals("/v1/models", list.path)
                assertEquals("/v1/chat/completions", chat.path)
                assertNull(list.getHeader("Authorization"))
                assertNull(chat.getHeader("Authorization"))
                assertEquals(0, proxy.requestCount)
            }
        }
    }

    @Test
    fun requestsModelIdsWithoutSendingAChatPrompt() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"data":[{"id":"beta"},{"id":"alpha"},{"id":"beta"},{"id":123},{}]}"""))
            val endpoint = ModelEndpoint(server.url("/team/v1/chat/completions"), "fake-list-key")
            assertEquals(ModelCatalog.Listed(listOf("alpha", "beta")), ModelClient().listModels(endpoint))
            val request = server.takeRequest()
            assertEquals("GET", request.method)
            assertEquals("/team/v1/models", request.path)
            assertEquals("Bearer fake-list-key", request.getHeader("Authorization"))
            assertEquals(0L, request.bodySize)
        }
    }

    @Test
    fun distinguishesUnavailableAndEmptyListsAndDoesNotFollowRedirects() = runBlocking {
        MockWebServer().use { server ->
            MockWebServer().use { redirect ->
                val endpoint = ModelEndpoint(server.url("/v1"), "fake-list-key")
                val client = ModelClient()
                server.enqueue(MockResponse().setResponseCode(405))
                server.enqueue(MockResponse().setResponseCode(401))
                server.enqueue(MockResponse().setBody("""{"data":[]}"""))
                server.enqueue(MockResponse().setBody("""{"unexpected":true}"""))
                server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", redirect.url("/models")))
                assertEquals(ModelCatalog.Failure.Unavailable, client.listModels(endpoint))
                assertEquals(ModelCatalog.Failure.AccessDenied, client.listModels(endpoint))
                assertEquals(ModelCatalog.Failure.Empty, client.listModels(endpoint))
                assertEquals(ModelCatalog.Failure.Response, client.listModels(endpoint))
                assertEquals(ModelCatalog.Failure.Response, client.listModels(endpoint))
                assertEquals(5, server.requestCount)
                assertEquals(0, redirect.requestCount)
            }
        }
    }

    @Test
    fun connectionProfilesReadTheOldFormatAndRoundTripSeparateKeysAndTheActiveModel() {
        val old = """{"address":"https://one.example.test/v1","model":"first-model","key":"fake-first-key"}"""
        val legacy = ConnectionProfiles.decode(old.encodeToByteArray())
        assertEquals("first-model", legacy.active?.model)
        val next = ModelConnection.parse("https://two.example.test/v1", "second-model", "fake-second-key")!!
        val roundTrip = ConnectionProfiles.decode(legacy.activate(next).encode())
        assertEquals("second-model", roundTrip.active?.model)
        val first = roundTrip.forAddress("https://one.example.test/v1")!!
        assertEquals("fake-first-key", first.apiKey)
        assertNull(roundTrip.forAddress("https://one.example.test/v2"))
        assertNull(roundTrip.forAddress("https://one.example.test:8443/v1"))
        val switched = ConnectionProfiles.decode(roundTrip.select(first.id).encode())
        assertEquals("first-model", switched.active?.model)
        assertEquals("fake-second-key", switched.forAddress(next.address.toString())?.apiKey)
        assertEquals(2, switched.entries.size)
    }

    @Test
    fun sameAddressModelsShareOneStoredKeyAndRemainIndependentlySelectable() {
        val address = "https://models.example.test/v1"
        val fast = ModelConnection.parse(address, "fast", "fake-original-key")!!
        val capable = ModelConnection.parse(address, "capable", "", fast)!!
        val other = ModelConnection.parse("https://models.example.test/team/v1", "other", "fake-other-key")!!
        val withBoth = ConnectionProfiles(listOf(fast)).activate(other).activate(capable)
        val decoded = ConnectionProfiles.decode(withBoth.encode())
        assertEquals(listOf(capable.id, other.id, fast.id), decoded.entries.map { it.id })
        val stored = JSONObject(withBoth.encode().decodeToString())
        assertEquals(2, stored.getInt("version"))
        assertEquals(2, stored.getJSONObject("keys").length())
        assertEquals("fake-original-key", stored.getJSONObject("keys").getString(address))
        assertEquals(listOf(false, false, false), List(3) { stored.getJSONArray("profiles").getJSONObject(it).has("key") })

        val switched = decoded.select(fast.id)
        assertEquals(fast.id, switched.active?.id)
        val rotated = switched.activate(ModelConnection.parse(address, "fast", "fake-new-key")!!)
        assertEquals("fake-new-key", rotated.find(capable.id)?.apiKey)
        assertEquals("fake-other-key", rotated.find(other.id)?.apiKey)
        val removed = ConnectionProfiles.decode(rotated.remove(fast.id).encode())
        assertEquals(capable.id, removed.active?.id)
        assertEquals("fake-new-key", removed.forModel(" HTTPS://MODELS.example.test/v1 ", " capable ")?.apiKey)
        assertNull(removed.find(fast.id))
        assertNull(removed.remove(capable.id).forAddress(address))
    }

    @Test
    fun addsCatalogModelsTogetherWithoutChangingTheDefaultOrExistingReplyModes() {
        val address = "https://models.example.test/v1"
        val original = ModelConnection.parse(address, "fictional-original", "fake-original-key", streamReplies = true)!!
        val other = ModelConnection.parse("https://other.example.test/v1", "fictional-default", "fake-unrelated-key")!!
        val first = "fictional-story"
        val second = "fictional-notes"
        val empty = ConnectionProfiles().addCatalogModels(address, "fake-original-key", listOf(second, first), false)
        assertEquals(second, empty.active?.model)

        val saved = ConnectionProfiles(listOf(other, original))
        val added = saved.addCatalogModels(address, "", listOf(first, original.model, second, " $first "), false)
        val restored = ConnectionProfiles.decode(added.encode())
        assertEquals(listOf(other.model, original.model, first, second), restored.entries.map { it.model })
        assertEquals(other.id, restored.active?.id)
        assertTrue(restored.find(original.id)!!.streamReplies)
        assertFalse(restored.forModel(address, first)!!.streamReplies)
        assertFalse(restored.forModel(address, second)!!.streamReplies)
        assertEquals("fake-original-key", restored.forModel(address, second)?.apiKey)
        assertSame(restored, restored.addCatalogModels(address, "fake-ignored-key", listOf(first, second), true))

        val rotated = restored.addCatalogModels(address, "fake-replacement-key", listOf("fictional-third"), true)
        assertEquals("fake-replacement-key", rotated.find(original.id)?.apiKey)
        assertEquals("fake-replacement-key", rotated.forModel(address, first)?.apiKey)
        assertEquals("fake-unrelated-key", rotated.active?.apiKey)
        assertTrue(rotated.find(original.id)!!.streamReplies)
        assertFalse(rotated.forModel(address, first)!!.streamReplies)
    }

    @Test
    fun removingAConnectionPreservesTheOrderAndKeysOfTheOtherAddresses() {
        val first = ModelConnection.parse("https://api.example.test/v1", "default", "fake-first-key")!!
        val second = ModelConnection.parse("https://api.example.test/team/v1", "next", "fake-second-key")!!
        val third = ModelConnection.parse("https://other.example.test/v1", "other", "fake-third-key")!!
        val profiles = ConnectionProfiles(listOf(first, second, third))

        val withoutInactive = profiles.remove(second.id)
        assertEquals(listOf(first, third), withoutInactive.entries)
        assertNull(withoutInactive.forAddress(second.address.toString()))

        val withoutDefault = profiles.remove(requireNotNull(profiles.forModel(" https://API.example.test/v1 ", "default")).id)
        val reloaded = ConnectionProfiles.decode(withoutDefault.encode())
        assertEquals(listOf(second.address, third.address), reloaded.entries.map { it.address })
        assertEquals("fake-second-key", reloaded.active?.apiKey)
        assertEquals("fake-third-key", reloaded.forAddress(third.address.toString())?.apiKey)
        assertNull(reloaded.forAddress(first.address.toString()))
        val empty = reloaded.remove(third.id).remove(second.id)
        assertNull(ConnectionProfiles.decode(empty.encode()).active)
    }

    @Test
    fun sendsContextAndStreamsDeltasInOrder() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                "data: {\"choices\":[{\"delta\":{\"content\":\"Come \"}}]}\n\n" +
                    "data: {\"choices\":[{\"delta\":{\"content\":\"in.\"}}]}\n\n" +
                    "data: [DONE]\n\n",
            ))
            val config = ModelConnection(server.url("/v1/"), "fixture-model", "fake-test-key")
            val context = listOf(ChatTurn("system", "You are a fictional archivist."), ChatTurn("user", "Hello!"))
            val reply = runBlocking { ModelClient().reply(config, context).toList() }
            assertEquals(listOf("Come ", "in."), reply)
            val request = server.takeRequest()
            assertEquals("/v1/chat/completions", request.path)
            assertEquals("Bearer fake-test-key", request.getHeader("Authorization"))
            val payload = JSONObject(request.body.readUtf8())
            assertEquals("fixture-model", payload.getString("model"))
            assertFalse(payload.has("temperature"))
            assertFalse(payload.has("top_p"))
            assertFalse(payload.has("frequency_penalty"))
            assertFalse(payload.has("presence_penalty"))
            assertFalse(payload.has("max_tokens"))
            assertFalse(payload.has("max_completion_tokens"))
            assertEquals("You are a fictional archivist.", payload.getJSONArray("messages").getJSONObject(0).getString("content"))
        }
    }

    @Test
    fun reportsThinkingOnceWithoutIncludingReasoningInTheReply() = runBlocking {
        MockWebServer().use { server ->
            val client = ModelClient()
            val config = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
            val turns = listOf(ChatTurn("user", "Open the fictional archive."))
            for (fixture in listOf(
                """{"reasoning_content":"A synthetic marker."}""",
                """{"reasoning":"A synthetic marker."}""",
                """{"reasoning_details":[{"type":"reasoning.text","text":"A synthetic marker."}]}""",
            )) {
                server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                    "data: {\"choices\":[{\"delta\":{\"reasoning_content\":null,\"reasoning\":\" \",\"reasoning_details\":[]}}]}\n\n" +
                        "data: {\"choices\":[{\"delta\":$fixture}]}\n\n" +
                        "data: {\"choices\":[{\"delta\":$fixture}]}\n\n" +
                        "data: {\"choices\":[{\"delta\":{\"content\":\"The archive is open.\"}}]}\n\n" +
                        "data: [DONE]\n\n",
                ))
                assertEquals(
                    listOf(ReplyUpdate.Thinking, ReplyUpdate.Text("The archive is open.")),
                    client.replyUpdates(config, turns).toList(),
                )
            }

            server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                "data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"A synthetic marker.\"},\"finish_reason\":\"length\"}]}\n\n" +
                    "data: [DONE]\n\n",
            ))
            val updates = mutableListOf<ReplyUpdate>()
            val failure = runCatching { client.replyUpdates(config, turns).toList(updates) }.exceptionOrNull() as ModelError
            assertEquals("output_limit", failure.reason)
            assertEquals(listOf(ReplyUpdate.Thinking), updates)
        }
    }

    @Test
    fun sendsThinkingOverrideOnlyToSupportedDeepSeekConnections() = runBlocking {
        val outbound = AtomicReference<JSONObject>()
        val client = ModelClient(OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val buffer = Buffer()
            requireNotNull(request.body).writeTo(buffer)
            outbound.set(JSONObject(buffer.readUtf8()))
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"choices":[{"message":{"content":"The archive is open."}}]}"""
                    .toResponseBody("application/json".toMediaType()))
                .build()
        }.build())
        val turns = listOf(ChatTurn("user", "Open the fictional archive."))

        suspend fun payload(address: String, model: String, thinking: DeepSeekThinking): JSONObject {
            val config = requireNotNull(ModelConnection.parse(address, model, "synthetic-test-key"))
            val settings = GenerationSettings(maxOutputTokens = 768, deepSeekThinking = thinking)
            client.reply(config, turns, settings).toList()
            return requireNotNull(outbound.get())
        }

        val direct = ModelPreset.DeepSeek.address
        val flash = payload(direct, "deepseek-flash", DeepSeekThinking.Disabled)
        assertEquals("disabled", flash.getJSONObject("thinking").getString("type"))
        val pro = payload("$direct/v1", "deepseek-v4-pro", DeepSeekThinking.Enabled)
        assertEquals("enabled", pro.getJSONObject("thinking").getString("type"))
        assertEquals(768, pro.getInt("max_tokens"))
        assertFalse(payload(direct, "deepseek-flash", DeepSeekThinking.Default).has("thinking"))
        assertFalse(payload(direct, "fixture-model", DeepSeekThinking.Enabled).has("thinking"))
        assertFalse(payload("https://provider.example/v1", "deepseek-flash", DeepSeekThinking.Disabled).has("thinking"))
    }

    @Test
    fun usesTheOpenAIOutputLimitFieldAndExplainsAnEmptyLengthLimitedReply() {
        val config = ModelConnection.parse("https://api.openai.com/v1/chat/completions", "fixture-model", "synthetic-test-key")!!
        val outbound = AtomicReference<JSONObject>()
        val client = ModelClient(OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val buffer = Buffer()
            requireNotNull(request.body).writeTo(buffer)
            outbound.set(JSONObject(buffer.readUtf8()))
            val body = """{"choices":[{"message":{"content":null},"finish_reason":"length"}]}"""
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build())
        val failure = assertThrows(ModelError::class.java) {
            runBlocking {
                client.reply(config, listOf(ChatTurn("user", "Hello!")), GenerationSettings(maxOutputTokens = 384)).toList()
            }
        }
        assertEquals("output_limit", failure.reason)
        val payload = requireNotNull(outbound.get())
        assertEquals(384, payload.getInt("max_completion_tokens"))
        assertFalse(payload.has("max_tokens"))
        assertFalse(payload.has("temperature"))
    }

    @Test
    fun truncatedStreamFailsInsteadOfSavingAnIncompleteReply() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                "data: {\"choices\":[{\"delta\":{\"content\":\"Unfinished\"}}]}\n\n",
            ))
            val config = ModelConnection(server.url("/v1"), "fixture-model", "fake-test-key")
            val error = assertThrows(ModelError::class.java) {
                runBlocking { ModelClient().reply(config, listOf(ChatTurn("user", "Hello!"))).toList() }
            }
            assertEquals("stream", error.reason)
        }
    }

    @Test
    fun testConnectionSendsOnlyTheTestPromptAndNeedsAUsableFinishedReply() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                "data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"internal\"}}]}\n\n" +
                    "data: {\"choices\":[{\"delta\":{\"content\":\"OK\"}}]}\n\ndata: [DONE]\n\n",
            ))
            server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                "data: {\"choices\":[{\"delta\":{\"content\":\" \"}}]}\n\ndata: [DONE]\n\n",
            ))
            val config = ModelConnection(server.url("/v1"), "fixture-model", "fake-test-key")
            val model = ModelClient()
            assertEquals(ConnectionTest.Passed, model.testConnection(config))
            val request = server.takeRequest()
            assertEquals("/v1/chat/completions", request.path)
            val payload = JSONObject(request.body.readUtf8())
            assertEquals("fixture-model", payload.getString("model"))
            assertEquals(true, payload.getBoolean("stream"))
            val messages = payload.getJSONArray("messages")
            assertEquals(1, messages.length())
            assertEquals("user", messages.getJSONObject(0).getString("role"))
            assertEquals("Reply with OK.", messages.getJSONObject(0).getString("content"))
            assertEquals(ConnectionTest.Reply, model.testConnection(config))

            server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                "data: {\"choices\":[{\"delta\":{\"content\":\"OK\"}}]}\n\n",
            ))
            assertEquals(ConnectionTest.Reply, model.testConnection(config))

            server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                "data: {\"choices\":[{\"delta\":{\"content\":\"OK\"},\"finish_reason\":\"stop\"}]}\n\n",
            ))
            assertEquals(ConnectionTest.Passed, model.testConnection(config))
        }
    }

    @Test
    fun anInterruptedStreamCanSaveOnlyTextThatWasReceived() {
        MockWebServer().use { server ->
            val config = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
            val turns = listOf(ChatTurn("user", "Where is the atlas?"))
            val client = ModelClient()
            val partial = "data: {\"choices\":[{\"delta\":{\"content\":\"It is beside\"}}]}\n\n"
            val responses = listOf(
                MockResponse().setBody(partial),
                MockResponse().setBody(partial + "data: {\"choices\":["),
                MockResponse().setBody(partial + ": " + " ".repeat(2048) + "\n")
                    .setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY),
            )
            for (response in responses) {
                server.enqueue(response.addHeader("Content-Type", "text/event-stream"))
                val received = mutableListOf<String>()
                val failure = assertThrows(ModelError::class.java) { runBlocking { client.reply(config, turns).toList(received) } }
                assertTrue(failure.canSavePartialReply)
                assertEquals(listOf("It is beside"), received)
            }
        }
    }

    @Test
    fun rejectsProviderAbortReasonsForStreamedAndBufferedReplies() {
        MockWebServer().use { server ->
            val config = ModelConnection(server.url("/v1"), "fixture-model", "fake-test-key")
            val turns = listOf(ChatTurn("user", "Hello!"))
            val model = ModelClient()
            for (reason in listOf("aborted", "insufficient_system_resource", "error")) {
                server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                    "data: {\"choices\":[{\"delta\":{\"content\":\"Partial\"}}]}\n\n" +
                        "data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"$reason\"}]}\n\ndata: [DONE]\n\n",
                ))
                val failure = assertThrows(ModelError::class.java) { runBlocking { model.reply(config, turns).toList() } }
                assertFalse(failure.canSavePartialReply)

                server.enqueue(MockResponse().addHeader("Content-Type", "application/json").setBody(
                    """{"choices":[{"message":{"content":"Partial"},"finish_reason":"$reason"}]}""",
                ))
                assertEquals(ConnectionTest.Reply, runBlocking { model.testConnection(config) })
            }
        }
    }

    @Test
    fun distinguishesBillingLimitsFromTemporaryLimitsInRepliesAndModelDiscovery() = runBlocking {
        MockWebServer().use { server ->
            val config = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-key")
            val endpoint = ModelEndpoint(config.address, config.apiKey)
            val client = ModelClient()
            val turns = listOf(ChatTurn("user", "Where is the fictional garden?"))
            val quotaCodes = listOf(
                "insufficient_quota", "credit_balance_exhausted", "organization_spend_limit_exceeded",
                "project_spend_limit_exceeded", "api_key_spend_limit_exceeded", "organization_usage_limit_exceeded",
            )
            fun error(status: Int, fields: JSONObject) = MockResponse().setResponseCode(status)
                .addHeader("Content-Type", "application/json").setBody(JSONObject().put("error", fields).toString())

            for (code in quotaCodes) {
                server.enqueue(error(429, JSONObject().put("code", code)))
                assertEquals(ConnectionTest.Quota, client.testConnection(config))
            }
            server.enqueue(error(429, JSONObject().put("code", 429).put("type", "insufficient_quota")))
            assertEquals(ModelCatalog.Failure.Quota, client.listModels(endpoint))
            val rate = JSONObject().put("code", "rate_limit_exceeded").put("message", "Fictional text says insufficient_quota")
            server.enqueue(error(429, rate))
            assertEquals(ModelCatalog.Failure.Rate, client.listModels(endpoint))
            val inFlight = JSONObject().put("reason", "in_flight_budget_exhausted")
            server.enqueue(error(402, JSONObject().put("code", 402).put("metadata", inFlight)))
            assertEquals(ConnectionTest.Rate, client.testConnection(config))

            server.enqueue(error(200, JSONObject().put("code", "insufficient_quota")))
            assertEquals(ConnectionTest.Quota, client.testConnection(config))
            server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                "data: {\"choices\":[{\"delta\":{\"content\":\"A fictional reply.\"}}]}\n\n" +
                    "data: {\"error\":{\"code\":402}}\n\n",
            ))
            val received = mutableListOf<String>()
            val failure = runCatching { client.reply(config, turns).toList(received) }.exceptionOrNull() as ModelError
            assertEquals("quota", failure.reason)
            assertTrue(failure.canSavePartialReply)
            assertEquals(listOf("A fictional reply."), received)
        }
    }

    @Test
    fun testConnectionDistinguishesProviderFailures() = runBlocking {
        MockWebServer().use { server ->
            val config = ModelConnection(server.url("/v1"), "fixture-model", "fake-test-key")
            val model = ModelClient()
            val expectations = mapOf(
                401 to ConnectionTest.AccessDenied,
                402 to ConnectionTest.Quota,
                403 to ConnectionTest.AccessDenied,
                404 to ConnectionTest.Endpoint,
                429 to ConnectionTest.Rate,
                500 to ConnectionTest.Reply,
            )
            for ((code, expected) in expectations) {
                server.enqueue(MockResponse().setResponseCode(code).setBody("private provider diagnostic"))
                assertEquals(expected, model.testConnection(config))
            }
        }
    }
}
