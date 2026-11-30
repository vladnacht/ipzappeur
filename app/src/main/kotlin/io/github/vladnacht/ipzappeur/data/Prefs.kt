package io.github.vladnacht.ipzappeur.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.vladnacht.ipzappeur.data.model.Account
import io.github.vladnacht.ipzappeur.data.model.StreamFormat
import io.github.vladnacht.ipzappeur.data.xtream.XtreamJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException

fun createPrefsStore(
    file: File,
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
): DataStore<Preferences> = PreferenceDataStoreFactory.create(
    // A file damaged by a power cut starts fresh: one more login beats a crash at every launch.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
    scope = scope,
) { file }

/** Account, favorites and settings, in the app's private storage. Never log what it holds. */
class Prefs(private val store: DataStore<Preferences>) {

    // A read error (storage trouble) falls back to defaults instead of crashing the app.
    private val data: Flow<Preferences> = store.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }

    // A write that fails (storage full) is dropped: losing one favorite beats crashing on every key press.
    private suspend fun write(change: (MutablePreferences) -> Unit) {
        try {
            store.edit { change(it) }
        } catch (e: IOException) {
            // nothing to do: the value stays as it was
        }
    }

    val account: Flow<Account?> = data.map { p ->
        p[ACCOUNT]?.let { runCatching { XtreamJson.decodeFromString<Account>(it) }.getOrNull() }
    }.distinctUntilChanged()

    suspend fun setAccount(account: Account?) {
        write { p ->
            if (account == null) p.remove(ACCOUNT) else p[ACCOUNT] = XtreamJson.encodeToString(Account.serializer(), account)
        }
    }

    val favorites: Flow<Set<String>> = data.map { it[FAVORITES].orEmpty() }.distinctUntilChanged()

    suspend fun toggleFavorite(id: String) {
        write { p ->
            val current = p[FAVORITES].orEmpty()
            p[FAVORITES] = if (id in current) current - id else current + id
        }
    }

    val lastChannelId: Flow<String?> = data.map { it[LAST_CHANNEL] }.distinctUntilChanged()

    suspend fun setLastChannelId(id: String?) {
        write { p -> if (id == null) p.remove(LAST_CHANNEL) else p[LAST_CHANNEL] = id }
    }

    val streamFormat: Flow<StreamFormat> = data.map { p ->
        p[STREAM_FORMAT]?.let { runCatching { StreamFormat.valueOf(it) }.getOrNull() } ?: StreamFormat.AUTO
    }.distinctUntilChanged()

    suspend fun setStreamFormat(format: StreamFormat) {
        write { it[STREAM_FORMAT] = format.name }
    }

    val autoReconnect: Flow<Boolean> = data.map { it[AUTO_RECONNECT] ?: true }.distinctUntilChanged()

    suspend fun setAutoReconnect(enabled: Boolean) {
        write { it[AUTO_RECONNECT] = enabled }
    }

    val resumeLast: Flow<Boolean> = data.map { it[RESUME_LAST] ?: true }.distinctUntilChanged()

    suspend fun setResumeLast(enabled: Boolean) {
        write { it[RESUME_LAST] = enabled }
    }

    suspend fun clearAll() {
        write { it.clear() }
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
