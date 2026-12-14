package io.github.vladnacht.ipzappeur.ui.login

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.vladnacht.ipzappeur.AppGraph
import io.github.vladnacht.ipzappeur.R
import io.github.vladnacht.ipzappeur.data.LoginFailure
import io.github.vladnacht.ipzappeur.data.loginFailureOf
import io.github.vladnacht.ipzappeur.data.M3uChannelSource
import io.github.vladnacht.ipzappeur.data.XtreamChannelSource
import io.github.vladnacht.ipzappeur.data.model.Account
import io.github.vladnacht.ipzappeur.data.xtream.XtreamClient
import io.github.vladnacht.ipzappeur.data.xtream.XtreamUrls
import io.github.vladnacht.ipzappeur.data.xtream.normalizePlaylistUrl
import io.github.vladnacht.ipzappeur.data.xtream.normalizeServerUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

class LoginViewModel(private val graph: AppGraph) : ViewModel() {
    enum class Tab { XTREAM, M3U }

    data class Ui(
        val tab: Tab = Tab.XTREAM,
        val server: String = "",
        val user: String = "",
        val pass: String = "",
        val m3uUrl: String = "",
        val showPass: Boolean = false,
        val busy: Boolean = false,
        val error: ErrorText? = null,
    )

    /** A message to show, with the status code the server sent when there is one. */
    data class ErrorText(@StringRes val text: Int, val code: Int? = null)

    /** A failure the user can act on, carried as the message to show. */
    private class LoginError(@StringRes val text: Int) : Exception()

    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui

    fun update(change: (Ui) -> Ui) = _ui.update(change)

    /** Puts the saved account in the form, so a new server address or password is a small edit, not a retype. */
    fun fillFromSavedAccount() {
        viewModelScope.launch {
            _ui.value = when (val account = graph.prefs.account.first()) {
                is Account.Xtream -> Ui(server = account.server, user = account.username, pass = account.password)
                is Account.M3u -> Ui(tab = Tab.M3U, m3uUrl = account.url)
                null -> Ui()
            }
        }
    }

    fun connect(onDone: () -> Unit) {
        val form = _ui.value
        if (form.busy) return
        _ui.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val error = try {
                if (form.tab == Tab.XTREAM) connectXtream(form) else connectM3u(form)
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: LoginError) {
                ErrorText(e.text)
            } catch (e: Exception) {
                // Network trouble or anything unexpected: the user gets a message that says what
                // to check, never a crash.
                explain(e, form)
            }
            // What was typed stays in place after a failure.
            if (error == null) {
                _ui.value = Ui() // the password must not linger in memory or reappear after a logout
                onDone()
            } else {
                _ui.update { it.copy(busy = false, error = error) }
            }
        }
    }

    private fun explain(error: Exception, form: Ui): ErrorText {
        val xtream = form.tab == Tab.XTREAM
        val address = if (xtream) form.server else form.m3uUrl
        val https = address.trim().startsWith("https://", ignoreCase = true)
        return when (val failure = loginFailureOf(error, https)) {
            LoginFailure.UnknownHost -> ErrorText(R.string.err_unknown_host)
            LoginFailure.Https -> ErrorText(R.string.err_https)
            LoginFailure.Timeout -> ErrorText(R.string.err_timeout)
            LoginFailure.BadCredentials -> ErrorText(if (xtream) R.string.err_auth else R.string.err_m3u)
            is LoginFailure.ServerError -> ErrorText(if (xtream) R.string.err_server else R.string.err_server_m3u, failure.code)
            LoginFailure.Unreachable -> ErrorText(R.string.err_unreachable)
        }
    }

    private suspend fun connectXtream(form: Ui) {
        if (form.server.isBlank() || form.user.isBlank() || form.pass.isBlank()) throw LoginError(R.string.err_missing)
        val server = try {
            normalizeServerUrl(form.server)
        } catch (e: IllegalArgumentException) {
            throw LoginError(R.string.err_address)
        }
        val client = XtreamClient(graph.http, XtreamUrls(server, form.user.trim(), form.pass))
        val info = client.login()
        if (!info.auth) throw LoginError(R.string.err_auth)
        if (!info.active) throw LoginError(R.string.err_expired)
        loadChannels(XtreamChannelSource(client))
        // The account is saved only once the channel list is in, so a half-finished login never sticks.
        graph.prefs.setAccount(
            Account.Xtream(server, form.user.trim(), form.pass, info.allowedFormats, info.expiresAt, info.status, info.maxConnections),
        )
    }

    private suspend fun connectM3u(form: Ui) {
        if (form.m3uUrl.isBlank()) throw LoginError(R.string.err_missing)
        val url = normalizePlaylistUrl(form.m3uUrl)
        loadChannels(M3uChannelSource(graph.http, url))
        graph.prefs.setAccount(Account.M3u(url))
    }

    private suspend fun loadChannels(source: io.github.vladnacht.ipzappeur.data.ChannelSource) {
        graph.repo.refresh(source).onFailure { e ->
            throw if (e is IllegalArgumentException) LoginError(R.string.err_m3u) else IOException(e)
        }
        if (graph.repo.catalog.value.channels.isEmpty()) {
            graph.repo.clear()
            throw LoginError(R.string.err_empty)
        }
    }
}
