package io.github.vladnacht.ipzappeur.data

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** The server answered, but with an error status. Providers use odd codes (513, 884) to refuse a login. */
class HttpStatusException(val code: Int) : IOException("HTTP $code")

/** Why a connection to the provider failed, in terms the user can act on. */
sealed interface LoginFailure {
    data object UnknownHost : LoginFailure
    data object Https : LoginFailure
    data object Timeout : LoginFailure
    data object BadCredentials : LoginFailure
    data class ServerError(val code: Int) : LoginFailure
    data object Unreachable : LoginFailure
}

/**
 * Reads the real cause through the wrappers added on the way up. [https] says whether the
 * address was typed with https://: a refused or failed secure connection then most often
 * means the provider only serves plain http.
 */
fun loginFailureOf(error: Throwable, https: Boolean): LoginFailure {
    val chain = generateSequence(error) { it.cause }.take(8).toList()
    chain.forEach { e ->
        when (e) {
            is UnknownHostException -> return LoginFailure.UnknownHost
            is HttpStatusException ->
                return if (e.code == 401 || e.code == 403) LoginFailure.BadCredentials else LoginFailure.ServerError(e.code)
            is SSLException -> return LoginFailure.Https
            is SocketTimeoutException -> return LoginFailure.Timeout
        }
    }
    if (https && chain.any { it is ConnectException }) return LoginFailure.Https
    return LoginFailure.Unreachable
}
