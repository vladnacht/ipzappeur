package io.github.vladnacht.ipzappeur.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

class LoginFailureTest {
    @Test
    fun aNameThatDoesNotResolveIsAnUnknownHost() =
        assertEquals(LoginFailure.UnknownHost, loginFailureOf(UnknownHostException("line.exemple.me"), https = false))

    @Test
    fun theCauseIsFoundThroughWrappers() =
        assertEquals(LoginFailure.UnknownHost, loginFailureOf(IOException(IOException(UnknownHostException("x"))), https = true))

    @Test
    fun refusedStatusCodesMeanBadCredentials() {
        assertEquals(LoginFailure.BadCredentials, loginFailureOf(HttpStatusException(401), https = false))
        assertEquals(LoginFailure.BadCredentials, loginFailureOf(HttpStatusException(403), https = false))
    }

    @Test
    fun otherStatusCodesAreReportedWithTheirCode() {
        assertEquals(LoginFailure.ServerError(513), loginFailureOf(HttpStatusException(513), https = false))
        assertEquals(LoginFailure.ServerError(884), loginFailureOf(IOException(HttpStatusException(884)), https = false))
    }

    @Test
    fun aFailedSecureConnectionSuggestsHttp() {
        assertEquals(LoginFailure.Https, loginFailureOf(SSLHandshakeException("handshake"), https = true))
        // No TLS at all on the server: the https port simply refuses the connection.
        assertEquals(LoginFailure.Https, loginFailureOf(ConnectException("refused"), https = true))
    }

    @Test
    fun aRefusedPlainConnectionIsJustUnreachable() =
        assertEquals(LoginFailure.Unreachable, loginFailureOf(ConnectException("refused"), https = false))

    @Test
    fun aSlowServerIsATimeout() =
        assertEquals(LoginFailure.Timeout, loginFailureOf(SocketTimeoutException("timeout"), https = false))

    @Test
    fun anythingElseIsUnreachable() {
        assertEquals(LoginFailure.Unreachable, loginFailureOf(IOException("reset"), https = false))
        assertEquals(LoginFailure.Unreachable, loginFailureOf(IllegalStateException("?"), https = false))
    }
}
