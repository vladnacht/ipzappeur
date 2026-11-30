package io.github.vladnacht.ipzappeur.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import io.github.vladnacht.ipzappeur.R
import io.github.vladnacht.ipzappeur.data.model.CAT_ALL
import io.github.vladnacht.ipzappeur.data.model.CAT_FAVORITES
import io.github.vladnacht.ipzappeur.data.model.NowNext
import io.github.vladnacht.ipzappeur.ui.common.IpzButton
import io.github.vladnacht.ipzappeur.ui.common.KeyHints
import io.github.vladnacht.ipzappeur.ui.common.LocalTouchUi
import io.github.vladnacht.ipzappeur.ui.common.LogoTile
import io.github.vladnacht.ipzappeur.ui.common.clockText
import io.github.vladnacht.ipzappeur.ui.common.safeArea
import io.github.vladnacht.ipzappeur.ui.theme.IpzColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun hourMinute(epochSec: Long): String = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(epochSec * 1000))

/** The name shown for a category id: the two built-in lists live in the string resources. */
@Composable
fun categoryLabel(id: String, name: String): String = when (id) {
    CAT_FAVORITES -> stringResource(R.string.cat_favorites)
    CAT_ALL -> stringResource(R.string.cat_all)
    else -> name
}

@Composable
internal fun qualityLabel(videoHeight: Int): String? = when {
    videoHeight <= 0 -> null
    videoHeight >= 2160 -> stringResource(R.string.quality_4k)
    videoHeight >= 720 -> stringResource(R.string.quality_hd, videoHeight)
    else -> stringResource(R.string.quality_sd, videoHeight)
}

@Composable
fun ProgramProgress(nowNext: NowNext?, modifier: Modifier = Modifier) {
    val now = nowNext?.now ?: return
    val fraction = ((System.currentTimeMillis() / 1000 - now.start).toFloat() / (now.end - now.start).coerceAtLeast(1)).coerceIn(0f, 1f)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(hourMinute(now.start), color = IpzColors.TextMuted, fontSize = 12.sp)
        Box(Modifier.weight(1f).height(4.dp).background(IpzColors.Divider, RoundedCornerShape(2.dp))) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(IpzColors.Accent, RoundedCornerShape(2.dp)))
        }
        Text(hourMinute(now.end), color = IpzColors.TextMuted, fontSize = 12.sp)
    }
}

/** Bottom band shown at each channel change and on OK; it hides by itself after five seconds. */
@Composable
fun InfoBar(
    ui: PlayerUi,
    videoHeight: Int,
    modifier: Modifier = Modifier,
    onChannels: () -> Unit = {},
    onFavorite: () -> Unit = {},
    onSettings: () -> Unit = {},
) {
    val channel = ui.channel ?: return
    Column(
        // A touch that misses a button stays on the bar instead of falling through and hiding it.
        modifier.fillMaxWidth().background(Color(0xF00B0F14)).pointerInput(Unit) {}.safeArea().padding(start = 40.dp, end = 40.dp, top = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Text(
                channel.number.toString(),
                modifier = Modifier.widthIn(min = 72.dp),
                color = IpzColors.Accent, fontSize = 40.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            )
            LogoTile(channel.logo, channel.name, 56.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        channel.name,
                        modifier = Modifier.weight(1f, fill = false),
                        color = IpzColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (ui.isFavorite) Text("★", color = IpzColors.Accent, fontSize = 18.sp)
                    qualityLabel(videoHeight)?.let {
                        Text(
                            it,
                            modifier = Modifier.background(IpzColors.SurfaceHigh, RoundedCornerShape(5.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
                            color = IpzColors.TextSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                ui.nowNext?.now?.let { now ->
                    Text(now.title, color = IpzColors.Text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    ProgramProgress(ui.nowNext)
                }
                ui.nowNext?.next?.let { next ->
                    Text(
                        stringResource(R.string.up_next, hourMinute(next.start), next.title),
                        color = IpzColors.TextMuted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(clockText(), color = IpzColors.Text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(
                        R.string.list_summary,
                        categoryLabel(ui.zapCategoryId, ui.zapCategoryName),
                        pluralStringResource(R.plurals.channels_count, ui.zapCount, ui.zapCount),
                    ),
                    color = IpzColors.TextMuted, fontSize = 12.sp,
                )
            }
        }
        if (LocalTouchUi.current) {
            // Under a finger the three actions of the remote become buttons.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IpzButton(stringResource(R.string.bar_channels), onChannels, primary = true, height = 40.dp)
                IpzButton(stringResource(if (ui.isFavorite) R.string.fav_remove else R.string.fav_add), onFavorite, height = 40.dp)
                IpzButton(stringResource(R.string.settings), onSettings, height = 40.dp)
            }
        }
        KeyHints(
            stringResource(R.string.key_ok) to stringResource(R.string.hint_list),
            stringResource(R.string.key_updown) to stringResource(R.string.hint_zap),
            stringResource(R.string.key_ok_long) to stringResource(R.string.hint_fav),
            stringResource(R.string.key_back) to stringResource(R.string.hint_hide),
        )
    }
}
