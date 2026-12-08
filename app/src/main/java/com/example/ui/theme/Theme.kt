package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class StudioThemeVariant(val label: String) {
    DARK_GREEN("Dark Green Studio"),
    EMERALD_CONTRAST("Emerald Contrast"),
    NEON_MATRIX("High-Contrast Neon")
}

@Immutable
data class StudioExtendedColors(
    val neonAccent: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val border: Color,
    val mutedText: Color,
    val codeBackground: Color,
    val keyword: Color,
    val stringLiteral: Color,
    val comment: Color,
    val numberLiteral: Color,
    val typeName: Color,
    val tag: Color,
    val attribute: Color
)

val LocalStudioColors = staticCompositionLocalOf {
    StudioExtendedColors(
        neonAccent = NeonGreenAccent,
        success = StudioSuccess,
        successContainer = StudioSuccessContainer,
        warning = StudioWarning,
        warningContainer = StudioWarningContainer,
        border = StudioBorder,
        mutedText = StudioTextMuted,
        codeBackground = StudioDeepBlack,
        keyword = SyntaxKeyword,
        stringLiteral = SyntaxString,
        comment = SyntaxComment,
        numberLiteral = SyntaxNumber,
        typeName = SyntaxType,
        tag = SyntaxTag,
        attribute = SyntaxAttr
    )
}

private val DarkGreenColorScheme = darkColorScheme(
    primary = EmeraldSecondary,
    onPrimary = StudioDeepBlack,
    primaryContainer = DarkGreenPrimary,
    onPrimaryContainer = MintTint,
    secondary = NeonGreenSoft,
    onSecondary = StudioDeepBlack,
    secondaryContainer = StudioSurfaceContainerHigh,
    onSecondaryContainer = StudioTextPrimary,
    tertiary = NeonGreenAccent,
    onTertiary = StudioDeepBlack,
    tertiaryContainer = Color(0xFF09361F),
    onTertiaryContainer = MintTint,
    background = StudioDeepBlack,
    onBackground = StudioTextPrimary,
    surface = StudioSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLowest = StudioDeepBlack,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF22352C),
    outline = StudioBorder,
    outlineVariant = Color(0xFF1B2B23),
    error = StudioError,
    onError = Color(0xFF2B000B),
    errorContainer = StudioErrorContainer,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val EmeraldContrastColorScheme = DarkGreenColorScheme.copy(
    primary = NeonGreenAccent,
    primaryContainer = Color(0xFF0E4D2D),
    background = Color(0xFF040806),
    surface = Color(0xFF0A120E),
    surfaceVariant = Color(0xFF111D17),
    surfaceContainer = Color(0xFF111D17),
    surfaceContainerHigh = Color(0xFF182A21)
)

private val NeonMatrixColorScheme = DarkGreenColorScheme.copy(
    primary = NeonGreenAccent,
    secondary = NeonGreenAccent,
    primaryContainer = Color(0xFF073B1E),
    background = Color(0xFF020403),
    surface = Color(0xFF070C09),
    surfaceVariant = Color(0xFF0E1812),
    surfaceContainer = Color(0xFF0E1812),
    surfaceContainerHigh = Color(0xFF15251C),
    outline = Color(0xFF2B593F)
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NethsaraStudioTheme(
    variant: StudioThemeVariant = StudioThemeVariant.DARK_GREEN,
    content: @Composable () -> Unit
) {
    val colorScheme = when (variant) {
        StudioThemeVariant.DARK_GREEN -> DarkGreenColorScheme
        StudioThemeVariant.EMERALD_CONTRAST -> EmeraldContrastColorScheme
        StudioThemeVariant.NEON_MATRIX -> NeonMatrixColorScheme
    }

    val extendedColors = StudioExtendedColors(
        neonAccent = NeonGreenAccent,
        success = StudioSuccess,
        successContainer = StudioSuccessContainer,
        warning = StudioWarning,
        warningContainer = StudioWarningContainer,
        border = colorScheme.outline,
        mutedText = StudioTextMuted,
        codeBackground = colorScheme.background,
        keyword = SyntaxKeyword,
        stringLiteral = SyntaxString,
        comment = SyntaxComment,
        numberLiteral = SyntaxNumber,
        typeName = SyntaxType,
        tag = SyntaxTag,
        attribute = SyntaxAttr
    )

    CompositionLocalProvider(LocalStudioColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = StudioShapes,
            content = content
        )
    }
}
