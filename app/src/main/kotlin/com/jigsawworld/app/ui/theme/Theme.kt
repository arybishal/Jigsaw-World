package com.jigsawworld.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val JigsawLightColorScheme = lightColorScheme(
    primary = JigsawColors.Primary,
    onPrimary = JigsawColors.OnPrimary,
    secondary = JigsawColors.Secondary,
    onSecondary = JigsawColors.OnSecondary,
    tertiary = JigsawColors.Highlight,
    background = JigsawColors.Background,
    onBackground = JigsawColors.TextPrimary,
    surface = JigsawColors.Surface,
    onSurface = JigsawColors.TextPrimary,
    surfaceVariant = JigsawColors.Divider,
    onSurfaceVariant = JigsawColors.TextSecondary,
    outline = JigsawColors.Divider,
    error = JigsawColors.Error,
    onError = JigsawColors.OnError,
)

/**
 * App theme. Light only for MVP. Dark mode is not a locked requirement,
 * so it is not added here; add it only with an owner decision.
 */
@Composable
fun JigsawWorldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JigsawLightColorScheme,
        typography = JigsawTypography,
        shapes = JigsawShapes,
        content = content,
    )
}
