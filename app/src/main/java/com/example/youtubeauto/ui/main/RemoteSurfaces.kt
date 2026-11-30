package com.example.youtubeauto.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.youtubeauto.theme.AppColors
import com.example.youtubeauto.theme.AppRadius

private val RedFill = Brush.verticalGradient(
    0f to Color(0xFFFA171D), 0.45f to Color(0xFFDC060B), 1f to Color(0xFF920005)
)
private val RedRim = Brush.verticalGradient(
    listOf(Color(0xFFFF555A), Color(0xFFB2060C), Color(0xFF720004))
)
private val GraphiteFill = Brush.verticalGradient(
    0f to Color(0xFF323232), 0.18f to Color(0xFF252525), 1f to Color(0xFF151515)
)
private val GraphiteRim = Brush.verticalGradient(
    listOf(Color(0xFF525252), Color(0xFF2D2D2D), Color(0xFF252525))
)

internal val PanelFill = Brush.verticalGradient(listOf(Color(0xFF151515), AppColors.CardPrimary))
internal val PanelRim = Color(0xFF303030)

internal fun Modifier.controlSurface(shape: Shape, primary: Boolean = false, enabled: Boolean = true): Modifier {
    val clipped = clip(shape)
    return if (!enabled) {
        clipped.background(AppColors.DisabledControl).border(1.dp, AppColors.BorderSubtle, shape)
    } else {
        clipped
            .background(if (primary) RedFill else GraphiteFill)
            .border(1.dp, if (primary) RedRim else GraphiteRim, shape)
    }
}

@Composable
internal fun RemoteActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(AppRadius.pill)
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp).controlSurface(shape, primary, enabled),
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = AppColors.TextPrimary,
            disabledContentColor = AppColors.TextTertiary
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        content = content
    )
}
