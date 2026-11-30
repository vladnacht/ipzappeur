package io.github.vladnacht.ipzappeur

import android.app.Application
import io.github.vladnacht.ipzappeur.data.ChannelCache
import io.github.vladnacht.ipzappeur.data.ChannelRepository
import io.github.vladnacht.ipzappeur.data.ChannelSource
import io.github.vladnacht.ipzappeur.data.M3uChannelSource
import io.github.vladnacht.ipzappeur.data.XtreamChannelSource
import io.github.vladnacht.ipzappeur.data.Prefs
import io.github.vladnacht.ipzappeur.data.createPrefsStore
import androidx.datastore.preferences.preferencesDataStoreFile
import io.github.vladnacht.ipzappeur.data.epg.EpgCache
import io.github.vladnacht.ipzappeur.data.epg.parseShortEpg
import io.github.vladnacht.ipzappeur.data.model.Account
import io.github.vladnacht.ipzappeur.data.xtream.XtreamClient
import io.github.vladnacht.ipzappeur.data.xtream.XtreamJson
import io.github.vladnacht.ipzappeur.data.xtream.XtreamUrls
import io.github.vladnacht.ipzappeur.player.ConnectivityWatcher
import io.github.vladnacht.ipzappeur.player.PlayerController
import io.github.vladnacht.ipzappeur.player.ReconnectPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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

    val prefs: Prefs by lazy { Prefs(createPrefsStore(app.preferencesDataStoreFile("ipzappeur"))) }

    val repo: ChannelRepository by lazy {
        ChannelRepository(ChannelCache(File(app.filesDir, "channels.json"), XtreamJson))
    }

    /** Lives as long as the process; everything in it runs on the main thread. */
    val mainScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val connectivity: ConnectivityWatcher by lazy { ConnectivityWatcher(app) }

    val player: PlayerController by lazy { PlayerController(app, ReconnectPolicy(), connectivity, mainScope) }

    fun xtreamClient(account: Account.Xtream): XtreamClient =
        XtreamClient(http, XtreamUrls(account.server, account.username, account.password))

    fun channelSource(account: Account): ChannelSource = when (account) {
        is Account.Xtream -> XtreamChannelSource(xtreamClient(account))
        is Account.M3u -> M3uChannelSource(http, account.url)
    }

    fun epgCache(client: XtreamClient): EpgCache =
        EpgCache({ id -> parseShortEpg(client.shortEpgBody(id), System.currentTimeMillis() / 1000) })
}
