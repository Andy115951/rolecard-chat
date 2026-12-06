package app.nicecard.tavern

enum class ModelPreset(val address: String, val model: String) {
    DeepSeek("https://api.deepseek.com", "deepseek-flash"),
    OpenAI("https://api.openai.com/v1", "gpt-5-mini"),
    Anthropic("https://api.anthropic.com/v1", "claude-haiku-5-5"),
    Gemini("https://generativelanguage.googleapis.com/v1beta", "gemini-3.5-flash-lite"),
    OpenRouter("https://openrouter.ai/api/v1", "openrouter/auto"),
    SiliconFlow("https://api.siliconflow.cn/v1", "deepseek-ai/DeepSeek-V4-Flash"),
    Custom("", "");

    companion object {
        fun forAddress(address: String): ModelPreset =
            entries.firstOrNull { it.address == address.trimEnd('/') } ?: Custom
    }
}
