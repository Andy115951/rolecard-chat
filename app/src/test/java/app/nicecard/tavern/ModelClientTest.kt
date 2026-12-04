package app.nicecard.tavern

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ModelClientTest {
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
        val switched = ConnectionProfiles.decode(roundTrip.select(first.address.toString()).encode())
        assertEquals("first-model", switched.active?.model)
        assertEquals("fake-second-key", switched.forAddress(next.address.toString())?.apiKey)
        assertEquals(2, switched.entries.size)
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
            assertEquals("You are a fictional archivist.", payload.getJSONArray("messages").getJSONObject(0).getString("content"))
        }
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
    fun testConnectionSendsOnlyTheTestPromptAndNeedsVisibleText() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                "data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"internal\"}}]}\n\n" +
                    "data: {\"choices\":[{\"delta\":{\"content\":\"OK\"}}]}\n\n",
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
