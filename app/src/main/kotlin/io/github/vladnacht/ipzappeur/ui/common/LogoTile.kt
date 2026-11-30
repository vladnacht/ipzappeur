package io.github.vladnacht.ipzappeur.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import io.github.vladnacht.ipzappeur.ui.theme.IpzColors

private val tileColors = listOf(
    Color(0xFF2E6F8E), Color(0xFF4D7A3A), Color(0xFF8E5B2E), Color(0xFF7A3A6E), Color(0xFF8E2E3E),
)

/** "Canal Sport 1" → "CS1", "Arte" → "AR". */
internal fun initialsOf(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(2)
        else -> words.take(3).joinToString("") { it.take(1) }
    }.uppercase()
}

/**
 * The channel logo, decoded at the size of the tile. Until it is there, or when the
 * provider gives none or a broken link, a coloured tile with the channel's initials.
 */
@Composable
fun LogoTile(logo: String?, name: String, size: Dp, modifier: Modifier = Modifier) {
    var loaded by remember(logo) { mutableStateOf(false) }
    val shape = RoundedCornerShape(size / 5)
    Box(modifier.size(size).clip(shape), contentAlignment = Alignment.Center) {
        if (!loaded) {
            Box(
                Modifier.fillMaxSize().background(tileColors[Math.floorMod(name.hashCode(), tileColors.size)]),
                contentAlignment = Alignment.Center,
            ) {
                Text(initialsOf(name), color = IpzColors.Text, fontSize = (size.value / 3).coerceAtLeast(12f).sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        if (logo != null) {
            val px = with(LocalDensity.current) { size.roundToPx() }
            val context = LocalContext.current
            AsyncImage(
                model = remember(logo, px) { ImageRequest.Builder(context).data(logo).size(Size(px, px)).build() },
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(size / 12),
                contentScale = ContentScale.Fit,
                onSuccess = { loaded = true },
            )
        }
    }
}
