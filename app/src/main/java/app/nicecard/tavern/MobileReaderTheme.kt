package app.nicecard.tavern

import android.os.Build
import android.view.Window
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import app.nicecard.tavern.ui.LocalMobileSheet
import app.nicecard.tavern.ui.LocalWorldBookPages
import app.nicecard.tavern.ui.tavernColorScheme

internal enum class ReaderAppearance { System, Light, Dark }

@Composable
internal fun mobileReaderColors(appearance: ReaderAppearance): ColorScheme {
    val dark = when (appearance) {
        ReaderAppearance.System -> isSystemInDarkTheme()
        ReaderAppearance.Light -> false
        ReaderAppearance.Dark -> true
    }
    val base = tavernColorScheme(dark)
    return if (dark) base.copy(
        primary = Color(0xFFF2B7C5), onPrimary = Color(0xFF452533),
        background = Color(0xFF211D20), onBackground = Color(0xFFF2E9E4),
        surface = Color(0xFF332B30), onSurface = Color(0xFFF7EEEA),
        surfaceContainerLowest = Color(0xFF211D20), surfaceContainerLow = Color(0xFF2B2529),
        surfaceContainer = Color(0xFF393036), surfaceContainerHigh = Color(0xFF332B30),
        surfaceContainerHighest = Color(0xFF493E41), onSurfaceVariant = Color(0xFFC4B7B4),
        primaryContainer = Color(0xFF49333D), onPrimaryContainer = Color(0xFFF2E9E4),
        secondaryContainer = Color(0xFF513941), onSecondaryContainer = Color(0xFFF2B7C5),
        outline = Color(0xFF695657), outlineVariant = Color(0xFF493E41),
        tertiary = Color(0xFFECC29B),
    ) else base.copy(
        primary = Color(0xFF77354B), onPrimary = Color.White,
        background = Color(0xFFFCF9F5), onBackground = Color(0xFF332D2C),
        surface = Color.White, onSurface = Color(0xFF282123),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFFFDFA),
        surfaceContainer = Color(0xFFF3EEE8), surfaceContainerHigh = Color(0xFFFFFDFA),
        surfaceContainerHighest = Color(0xFFF3EEE8), onSurfaceVariant = Color(0xFF716563),
        primaryContainer = Color(0xFFF2E4E5), onPrimaryContainer = Color(0xFF332D2C),
        secondaryContainer = Color(0xFFF7EAEB), onSecondaryContainer = Color(0xFF77354B),
        outline = Color(0xFFD9CFC7), outlineVariant = Color(0xFFEBE2DB),
        tertiary = Color(0xFF8C5B35),
    )
}

@Composable
internal fun MobileReaderTheme(appearance: ReaderAppearance, content: @Composable () -> Unit) {
    val colors = mobileReaderColors(appearance)
    val type = MaterialTheme.typography
    MaterialTheme(
        colorScheme = colors,
        typography = type.copy(
            titleLarge = type.titleLarge.copy(fontFamily = FontFamily.Serif, fontSize = 20.sp, lineHeight = 27.sp),
            bodyLarge = type.bodyLarge.copy(fontSize = 16.sp, lineHeight = 27.sp, letterSpacing = 0.sp),
            bodySmall = type.bodySmall.copy(lineHeight = 18.sp, letterSpacing = 0.sp),
            labelLarge = type.labelLarge.copy(letterSpacing = 0.sp),
        ),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides colors.onBackground,
            LocalMobileSheet provides mobileChatSheet,
            LocalWorldBookPages provides MobileWorldPages,
        ) {
            content()
        }
    }
}

@Suppress("DEPRECATION")
@Composable
internal fun ReaderSystemBars(window: Window, background: Color, dialog: Boolean = false) {
    val view = LocalView.current
    val light = background.luminance() > 0.5f
    DisposableEffect(window, light, dialog) {
        val controller = WindowCompat.getInsetsController(window, view)
        val previousStatus = controller.isAppearanceLightStatusBars
        val previousNavigation = controller.isAppearanceLightNavigationBars
        if (dialog) {
            // Full-screen dialogs have their own system bar colors on pre-edge-to-edge Android.
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= 29) {
                window.isNavigationBarContrastEnforced = false
                window.isStatusBarContrastEnforced = false
            }
        }
        controller.isAppearanceLightStatusBars = light
        controller.isAppearanceLightNavigationBars = light
        onDispose {
            controller.isAppearanceLightStatusBars = previousStatus
            controller.isAppearanceLightNavigationBars = previousNavigation
        }
    }
}
