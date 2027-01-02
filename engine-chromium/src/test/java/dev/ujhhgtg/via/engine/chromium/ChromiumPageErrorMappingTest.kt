package dev.ujhhgtg.via.engine.chromium

import dev.ujhhgtg.via.engine.LoadError
import dev.ujhhgtg.via.engine.SslErrorRequest
import org.junit.Assert.assertEquals
import org.junit.Test

class ChromiumPageErrorMappingTest {
    @Test
    fun mapsChromiumNetAndSslErrorsAccurately() {
        assertEquals(LoadError.Kind.HOST_LOOKUP, ChromiumPage.mapLoadError(-105))
        assertEquals(LoadError.Kind.HOST_LOOKUP, ChromiumPage.mapLoadError(-137))
        assertEquals(LoadError.Kind.CONNECT, ChromiumPage.mapLoadError(-102))
        assertEquals(LoadError.Kind.CONNECT, ChromiumPage.mapLoadError(-106))
        assertEquals(LoadError.Kind.CONNECT, ChromiumPage.mapLoadError(-109))
        assertEquals(LoadError.Kind.TIMEOUT, ChromiumPage.mapLoadError(-118))
        assertEquals(LoadError.Kind.TIMEOUT, ChromiumPage.mapLoadError(-7))
        assertEquals(LoadError.Kind.IO, ChromiumPage.mapLoadError(-101))
        assertEquals(LoadError.Kind.IO, ChromiumPage.mapLoadError(-21))
        assertEquals(LoadError.Kind.OTHER, ChromiumPage.mapLoadError(-999))

        assertEquals(SslErrorRequest.Kind.ID_MISMATCH, ChromiumPage.mapSslError(-200))
        assertEquals(SslErrorRequest.Kind.DATE_INVALID, ChromiumPage.mapSslError(-201))
        assertEquals(SslErrorRequest.Kind.UNTRUSTED, ChromiumPage.mapSslError(-202))
        assertEquals(SslErrorRequest.Kind.INVALID, ChromiumPage.mapSslError(-207))
    }
}
