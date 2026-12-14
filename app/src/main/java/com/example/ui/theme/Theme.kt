package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = BlueprintNavy,
    onPrimary = Color.White,
    primaryContainer = BlueprintNavyContainer,
    onPrimaryContainer = OnBlueprintNavyContainer,
    secondary = SafetyAmber,
    onSecondary = Color.White,
    secondaryContainer = SafetyAmberContainer,
    onSecondaryContainer = OnSafetyAmberContainer,
    tertiary = SiteEmerald,
    onTertiary = Color.White,
    tertiaryContainer = SiteEmeraldContainer,
    onTertiaryContainer = OnSiteEmeraldContainer,
    background = WarmAlabaster,
    onBackground = CharcoalInk,
    surface = PureSurface,
    onSurface = CharcoalInk,
    surfaceVariant = SoftConcrete,
    onSurfaceVariant = SlateMuted,
    outline = ConcreteOutline,
    outlineVariant = ConcreteOutlineVariant,
    error = AlertCrimson,
    onError = Color.White,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = OnAlertCrimsonContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = SkySteel,
    onPrimary = Color(0xFF0A1D2E),
    primaryContainer = SkySteelContainer,
    onPrimaryContainer = Color(0xFFD6E9FA),
    secondary = AmberLight,
    onSecondary = Color(0xFF331403),
    secondaryContainer = AmberDarkContainer,
    onSecondaryContainer = Color(0xFFFDE0CF),
    tertiary = EmeraldLight,
    onTertiary = Color(0xFF042618),
    tertiaryContainer = EmeraldDarkContainer,
    onTertiaryContainer = Color(0xFFCFF6E4),
    background = DeepSlateBg,
    onBackground = LightInk,
    surface = DarkCardSurface,
    onSurface = LightInk,
    surfaceVariant = DarkCardElevated,
    onSurfaceVariant = MutedSteel,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = Color(0xFFF07878),
    onError = Color(0xFF3A0808)
)

val LaporShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LaporProTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = LaporShapes,
        content = content
    )
}
