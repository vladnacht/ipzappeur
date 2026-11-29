package io.github.vladnacht.ipzappeur.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.vladnacht.ipzappeur.data.model.Account
import io.github.vladnacht.ipzappeur.data.model.StreamFormat
import io.github.vladnacht.ipzappeur.data.xtream.XtreamJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("ipzappeur")

/** Account, favorites and settings, in the app's private storage. Never log what it holds. */
class Prefs(context: Context) {
    private val store = context.applicationContext.store

    val account: Flow<Account?> = store.data.map { p ->
        p[ACCOUNT]?.let { runCatching { XtreamJson.decodeFromString<Account>(it) }.getOrNull() }
    }.distinctUntilChanged()

    suspend fun setAccount(account: Account?) {
        store.edit { p ->
            if (account == null) p.remove(ACCOUNT) else p[ACCOUNT] = XtreamJson.encodeToString(Account.serializer(), account)
        }
    }

    val favorites: Flow<Set<String>> = store.data.map { it[FAVORITES].orEmpty() }.distinctUntilChanged()

    suspend fun toggleFavorite(id: String) {
        store.edit { p ->
            val current = p[FAVORITES].orEmpty()
            p[FAVORITES] = if (id in current) current - id else current + id
        }
    }

    val lastChannelId: Flow<String?> = store.data.map { it[LAST_CHANNEL] }.distinctUntilChanged()

    suspend fun setLastChannelId(id: String?) {
        store.edit { p -> if (id == null) p.remove(LAST_CHANNEL) else p[LAST_CHANNEL] = id }
    }

    val streamFormat: Flow<StreamFormat> = store.data.map { p ->
        p[STREAM_FORMAT]?.let { runCatching { StreamFormat.valueOf(it) }.getOrNull() } ?: StreamFormat.AUTO
    }.distinctUntilChanged()

    suspend fun setStreamFormat(format: StreamFormat) {
        store.edit { it[STREAM_FORMAT] = format.name }
    }

    val autoReconnect: Flow<Boolean> = store.data.map { it[AUTO_RECONNECT] ?: true }.distinctUntilChanged()

    suspend fun setAutoReconnect(enabled: Boolean) {
        store.edit { it[AUTO_RECONNECT] = enabled }
    }

    val resumeLast: Flow<Boolean> = store.data.map { it[RESUME_LAST] ?: true }.distinctUntilChanged()

    suspend fun setResumeLast(enabled: Boolean) {
        store.edit { it[RESUME_LAST] = enabled }
    }

    suspend fun clearAll() {
        store.edit { it.clear() }
    }

    private companion object {
        val ACCOUNT = stringPreferencesKey("account")
        val FAVORITES = stringSetPreferencesKey("favorites")
        val LAST_CHANNEL = stringPreferencesKey("last_channel")
        val STREAM_FORMAT = stringPreferencesKey("stream_format")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val RESUME_LAST = booleanPreferencesKey("resume_last")
    }
}
