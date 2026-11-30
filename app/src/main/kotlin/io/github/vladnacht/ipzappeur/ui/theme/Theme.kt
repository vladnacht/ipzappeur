package io.github.vladnacht.ipzappeur.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

object IpzColors {
    val Background = Color(0xFF0B0F14)
    val Surface = Color(0xFF151B23)
    val SurfaceHigh = Color(0xFF1E2733)
    val Divider = Color(0xFF2A3441)
    val Outline = Color(0xFF3A4654)
    val Text = Color(0xFFF2F4F7)
    val TextMuted = Color(0xFFA3ADB8)
    val TextSoft = Color(0xFFCBD3DC)
    val Accent = Color(0xFFFFB020)
    val Alert = Color(0xFFFF8A65)
}

@Composable
fun IpzTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = IpzColors.Accent,
            onPrimary = IpzColors.Background,
            background = IpzColors.Background,
            onBackground = IpzColors.Text,
            surface = IpzColors.Surface,
            onSurface = IpzColors.Text,
            surfaceVariant = IpzColors.SurfaceHigh,
            onSurfaceVariant = IpzColors.TextMuted,
            border = IpzColors.Outline,
            error = IpzColors.Alert,
        ),
        content = content,
    )
}
