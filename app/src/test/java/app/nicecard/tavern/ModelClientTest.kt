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
            ModelProvider.DeepSeek to "https://api.deepseek.com/chat/completions",
            ModelProvider.OpenAI to "https://api.openai.com/v1/chat/completions",
            ModelProvider.OpenRouter to "https://openrouter.ai/api/v1/chat/completions",
            ModelProvider.SiliconFlow to "https://api.siliconflow.cn/v1/chat/completions",
        )
        routes.forEach { (preset, route) ->
            val config = requireNotNull(ModelConnection.parse(preset.baseUrl, preset.defaultModel, "fake-test-key"))
            assertEquals(route, config.chatUrl.toString())
            assertEquals(preset, ModelProvider.forAddress(config.address))
        }
        val custom = requireNotNull(ModelConnection.parse("https://api.example.com/v1", "fixture-model", "fake-test-key"))
        assertEquals(ModelProvider.Custom, ModelProvider.forAddress(custom.address))
    }

    @Test
    fun blankKeyCanOnlyReuseTheSavedKeyForTheSameAddress() {
        val deepSeek = ModelProvider.DeepSeek
        val saved = requireNotNull(ModelConnection.parse(deepSeek.baseUrl, deepSeek.defaultModel, "fake-test-key"))
        val same = ModelConnection.parse(deepSeek.baseUrl, "deepseek-v4-pro", "", saved)
        assertEquals("fake-test-key", same?.apiKey)
        val other = ModelProvider.OpenRouter
        assertNull(ModelConnection.parse(other.baseUrl, other.defaultModel, "", saved))
        assertNull(ModelConnection.parse(deepSeek.baseUrl + "/other", deepSeek.defaultModel, "", saved))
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
}
