package app.nicecard.tavern

import androidx.annotation.StringRes

@StringRes
internal fun ModelPreset.label(): Int = when (this) {
    ModelPreset.DeepSeek -> R.string.provider_deepseek
    ModelPreset.OpenAI -> R.string.provider_openai
    ModelPreset.Anthropic -> R.string.provider_anthropic
    ModelPreset.Gemini -> R.string.provider_gemini
    ModelPreset.OpenRouter -> R.string.provider_openrouter
    ModelPreset.SiliconFlow -> R.string.provider_siliconflow
    ModelPreset.Local -> R.string.provider_local
    ModelPreset.Custom -> R.string.provider_custom
}
