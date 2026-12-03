package app.nicecard.tavern

import androidx.annotation.StringRes
import okhttp3.HttpUrl

internal enum class ModelProvider(
    val baseUrl: String,
    val defaultModel: String,
    @param:StringRes val label: Int,
) {
    DeepSeek("https://api.deepseek.com", "deepseek-flash", R.string.provider_deepseek),
    OpenAI("https://api.openai.com/v1", "gpt-5-mini", R.string.provider_openai),
    OpenRouter("https://openrouter.ai/api/v1", "openrouter/auto", R.string.provider_openrouter),
    SiliconFlow("https://api.siliconflow.cn/v1", "deepseek-ai/DeepSeek-V4-Flash", R.string.provider_siliconflow),
    Custom("", "", R.string.provider_custom);

    companion object {
        fun forAddress(address: HttpUrl): ModelProvider =
            entries.firstOrNull { it.baseUrl == address.toString().trimEnd('/') } ?: Custom
    }
}
