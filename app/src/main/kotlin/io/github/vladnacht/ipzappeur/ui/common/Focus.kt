package io.github.vladnacht.ipzappeur.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import io.github.vladnacht.ipzappeur.ui.theme.IpzColors

val FieldShape = RoundedCornerShape(8.dp)

/**
 * Every focusable control of the app: the focused one always shows a white ring and a
 * lighter background, with no zoom, so the remote's position is never in doubt.
 */
@Composable
fun FocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    shape: Shape = FieldShape,
    container: Color = Color.Transparent,
    focusedContainer: Color = IpzColors.SurfaceHigh,
    contentColor: Color = IpzColors.Text,
    focusedContentColor: Color = contentColor,
    outline: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    // The TV component only listens to the remote. A finger (or the air mouse of a box) is
    // handled here, once, for every button, row, tab and switch of the app.
    val interaction = remember { MutableInteractionSource() }
    val click by rememberUpdatedState(onClick)
    val longClick by rememberUpdatedState(onLongClick)
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        interactionSource = interaction,
        // Without a long-press action there must be no long-press detection at all: an armed
        // detector swallows the tap of anyone who presses a button a little slowly.
        modifier = modifier.pointerInput(onLongClick != null) {
            val onLongPress: ((Offset) -> Unit)? = if (onLongClick != null) { _ -> longClick?.invoke() } else null
            detectTapGestures(
                onPress = { offset ->
                    val press = PressInteraction.Press(offset)
                    interaction.emit(press)
                    interaction.emit(if (tryAwaitRelease()) PressInteraction.Release(press) else PressInteraction.Cancel(press))
                },
                onLongPress = onLongPress,
                onTap = { click() },
            )
        },
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = container,
            contentColor = contentColor,
            focusedContainerColor = focusedContainer,
            focusedContentColor = focusedContentColor,
            pressedContainerColor = focusedContainer,
            pressedContentColor = focusedContentColor,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = 1f),
        border = ClickableSurfaceDefaults.border(
            border = outline?.let { Border(BorderStroke(1.5.dp, it), shape = shape) } ?: Border.None,
            focusedBorder = Border(BorderStroke(2.dp, IpzColors.Text), shape = shape),
        ),
        content = content,
    )
}
