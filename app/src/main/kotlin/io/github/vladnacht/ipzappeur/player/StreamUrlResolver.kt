package io.github.vladnacht.ipzappeur.player

import io.github.vladnacht.ipzappeur.data.model.Account
import io.github.vladnacht.ipzappeur.data.model.Channel
import io.github.vladnacht.ipzappeur.data.model.StreamFormat
import io.github.vladnacht.ipzappeur.data.xtream.XtreamUrls

object StreamUrlResolver {
    private const val TS = "ts"
    private const val HLS = "m3u8"

    /**
     * Extensions to try in order. On Android raw MPEG-TS is the most reliable with providers,
     * so Auto starts with it unless the provider only allows HLS. An M3U channel has one fixed URL.
     */
    fun extsToTry(account: Account, setting: StreamFormat): List<String> = when {
        account !is Account.Xtream -> listOf("")
        setting == StreamFormat.HLS -> listOf(HLS)
        setting == StreamFormat.TS -> listOf(TS)
        account.allowedFormats.isNotEmpty() && TS !in account.allowedFormats -> listOf(HLS, TS)
        else -> listOf(TS, HLS)
    }

    fun url(account: Account, channel: Channel, ext: String): String = when (account) {
        is Account.Xtream -> XtreamUrls(account.server, account.username, account.password).live(channel.id, ext)
        is Account.M3u -> channel.url ?: channel.id
    }
}
