package app.nicecard.tavern.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal val TavernShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
internal fun tavernColorScheme(dark: Boolean = isSystemInDarkTheme()) = if (dark) TavernDarkColors else TavernLightColors

// Only the phone conversation opts into the reading layout. Other surfaces keep their own density.
internal val LocalMobileSheet = staticCompositionLocalOf<ChatSettingsSheet?> { null }

private val TavernLightColors = lightColorScheme(
    primary = Color(0xFF663C4E),
    onPrimary = Color.White,
    background = Color(0xFFFAF5EF),
    onBackground = Color(0xFF291F20),
    surface = Color(0xFFFFFCF8),
    onSurface = Color(0xFF291F20),
    surfaceVariant = Color(0xFFF1E3D7),
    onSurfaceVariant = Color(0xFF55444A),
    primaryContainer = Color(0xFFF1DDE4),
    onPrimaryContainer = Color(0xFF422336),
    outline = Color(0xFF806C71),
    outlineVariant = Color(0xFFE6D8D3),
    surfaceContainerLow = Color(0xFFFBF2EC),
    surfaceContainer = Color(0xFFF2E7E3),
    secondaryContainer = Color(0xFFEFDFE3),
    onSecondaryContainer = Color(0xFF422B37),
    errorContainer = Color(0xFFFFE5DE),
    onErrorContainer = Color(0xFF611C22),
)

private val TavernDarkColors = darkColorScheme(
    primary = Color(0xFFF0BBCF),
    onPrimary = Color(0xFF412335),
    background = Color(0xFF20191E),
    onBackground = Color(0xFFFBECE7),
    surface = Color(0xFF30252A),
    onSurface = Color(0xFFFBECE7),
    surfaceVariant = Color(0xFF453540),
    onSurfaceVariant = Color(0xFFE5CCD2),
    primaryContainer = Color(0xFF543447),
    onPrimaryContainer = Color(0xFFFCE0E9),
    outline = Color(0xFFA98E98),
    outlineVariant = Color(0xFF624E58),
    surfaceContainerLow = Color(0xFF2B2027),
    surfaceContainer = Color(0xFF34262E),
    secondaryContainer = Color(0xFF513A46),
    onSecondaryContainer = Color(0xFFF7DFEA),
    errorContainer = Color(0xFF5D242C),
    onErrorContainer = Color(0xFFFFDCE2),
)
