package io.github.vladnacht.ipzappeur

import android.app.Application
import io.github.vladnacht.ipzappeur.data.ChannelCache
import io.github.vladnacht.ipzappeur.data.ChannelRepository
import io.github.vladnacht.ipzappeur.data.Prefs
import io.github.vladnacht.ipzappeur.data.epg.EpgCache
import io.github.vladnacht.ipzappeur.data.epg.parseShortEpg
import io.github.vladnacht.ipzappeur.data.model.Account
import io.github.vladnacht.ipzappeur.data.xtream.XtreamClient
import io.github.vladnacht.ipzappeur.data.xtream.XtreamJson
import io.github.vladnacht.ipzappeur.data.xtream.XtreamUrls
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/** Hand-rolled singletons: the app is too small for a dependency-injection framework. */
class AppGraph(private val app: Application) {

    val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    val prefs: Prefs by lazy { Prefs(app) }

    val repo: ChannelRepository by lazy {
        ChannelRepository(ChannelCache(File(app.filesDir, "channels.json"), XtreamJson))
    }

    fun xtreamClient(account: Account.Xtream): XtreamClient =
        XtreamClient(http, XtreamUrls(account.server, account.username, account.password))

    fun epgCache(client: XtreamClient): EpgCache =
        EpgCache({ id -> parseShortEpg(client.shortEpgBody(id), System.currentTimeMillis() / 1000) })
}
