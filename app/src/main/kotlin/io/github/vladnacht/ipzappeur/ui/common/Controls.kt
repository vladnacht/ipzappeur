package io.github.vladnacht.ipzappeur.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import io.github.vladnacht.ipzappeur.ui.theme.IpzColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A button in the two styles of the mockup: filled amber, or outlined. */
@Composable
fun IpzButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    outline: Color = IpzColors.Outline,
    textColor: Color = IpzColors.Text,
    height: Dp = 44.dp,
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.height(height),
        container = if (primary) IpzColors.Accent else Color.Transparent,
        focusedContainer = if (primary) IpzColors.Accent else IpzColors.SurfaceHigh,
        contentColor = if (primary) IpzColors.Background else textColor,
        outline = if (primary) null else outline,
    ) {
        Text(
            text,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
            fontSize = 15.sp,
            fontWeight = if (primary) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/** One choice of a segmented control (tabs, stream format). */
@Composable
fun SegmentButton(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.height(36.dp),
        shape = RoundedCornerShape(7.dp),
        container = if (selected) IpzColors.Text else Color.Transparent,
        focusedContainer = if (selected) IpzColors.Text else IpzColors.SurfaceHigh,
        contentColor = if (selected) IpzColors.Background else IpzColors.TextSoft,
    ) {
        Text(
            text,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** A labelled single-line field. Pressing OK on it opens the TV's own keyboard. */
@Composable
fun IpzTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    password: Boolean = false,
    onDone: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label.isNotEmpty()) {
            Text(label, color = IpzColors.TextSoft, fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = fieldModifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            singleLine = true,
            textStyle = TextStyle(color = IpzColors.Text, fontSize = 16.sp),
            cursorBrush = SolidColor(IpzColors.Accent),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = keyboardType,
                imeAction = imeAction,
            ),
            // "Done" on the last field closes the keyboard and submits, so the button need not be reached.
            keyboardActions = if (onDone == null) KeyboardActions.Default else KeyboardActions(onDone = {
                defaultKeyboardAction(ImeAction.Done)
                onDone()
            }),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            decorationBox = { inner ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(if (focused) IpzColors.SurfaceHigh else IpzColors.Surface, FieldShape)
                        .then(if (focused) Modifier.border(2.dp, IpzColors.Text, FieldShape) else Modifier)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) Text(placeholder, color = IpzColors.TextMuted, fontSize = 16.sp, maxLines = 1)
                    inner()
                }
            },
        )
    }
}

/** The remote keys that do something on the current screen, in the mockup's style. */
@Composable
fun KeyHints(vararg hints: Pair<String, String>, modifier: Modifier = Modifier) {
    if (LocalTouchUi.current) return // remote keys mean nothing under a finger
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        hints.forEach { (key, action) ->
            Text(
                key,
                modifier = Modifier
                    .border(1.dp, IpzColors.Outline, RoundedCornerShape(5.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                color = IpzColors.TextSoft,
                fontSize = 12.sp,
            )
            Text(action, color = IpzColors.TextMuted, fontSize = 12.sp)
        }
    }
}

/** Wall clock as HH:mm, refreshed often enough to never look stuck. */
@Composable
fun clockText(): String {
    val time by produceState(initialValue = formatClock()) {
        while (true) {
            delay(10_000)
            value = formatClock()
        }
    }
    return time
}

private fun formatClock(): String = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date())
