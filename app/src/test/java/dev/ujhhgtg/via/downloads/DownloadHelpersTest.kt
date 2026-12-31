package dev.ujhhgtg.via.downloads

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64

class DownloadHelpersTest {
    // --- DownloadNetwork.contentRangeLength ---

    @Test fun contentRangeLengthHandlesShortAndMalformedValuesSafely() {
        assertEquals(-1L, DownloadNetwork.contentRangeLength(null))
        assertEquals(-1L, DownloadNetwork.contentRangeLength(""))
        assertEquals(-1L, DownloadNetwork.contentRangeLength("bytes"))
        assertEquals(-1L, DownloadNetwork.contentRangeLength("*"))
        assertEquals(-1L, DownloadNetwork.contentRangeLength("bytes abc-99/*"))
        assertEquals(-1L, DownloadNetwork.contentRangeLength("bytes 0-abc/*"))
        assertEquals(-1L, DownloadNetwork.contentRangeLength("items 0-9/100"))
        assertEquals(1000L, DownloadNetwork.contentRangeLength("BYTES 0-99/1000 "))
        assertEquals(100L, DownloadNetwork.contentRangeLength("bytes 0-99/*"))
        assertEquals(12345L, DownloadNetwork.contentRangeLength("bytes */12345"))
    }

    // --- DownloadFiles.dispositionName & DownloadFiles.name ---

    @Test fun dispositionNameDecodesLeadingPercentEncodedUtf8Filename() {
        val header = "attachment; filename*=UTF-8''%E4%B8%AD%E6%96%87.zip"
        assertEquals("中文.zip", DownloadFiles.dispositionName(header))
    }

    @Test fun dispositionNameMatchesParametersCaseInsensitivelyAndKeepsQuotedSemicolons() {
        assertEquals("report.pdf", DownloadFiles.dispositionName("attachment; FILENAME=\"report.pdf\""))
        assertEquals("a;b.zip", DownloadFiles.dispositionName("attachment; filename=\"a;b.zip\"; size=42"))
        assertEquals("中文.zip", DownloadFiles.dispositionName("attachment; FILENAME*=utf-8''%E4%B8%AD%E6%96%87.zip"))
    }

    @Test fun dispositionNameAndUrlNamePreservePlusAndAvoidDoubleDecoding() {
        assertEquals(
            "c++ guide.pdf",
            DownloadFiles.dispositionName("attachment; filename*=UTF-8''c++%20guide.pdf"),
        )
        assertEquals(
            "a%20b.txt",
            DownloadFiles.name("https://example.com/dl", "attachment; filename*=UTF-8''a%2520b.txt", "text/plain"),
        )
        assertEquals(
            "app-v1+build 2.apk",
            DownloadFiles.name("https://example.com/app-v1+build%202.apk", null, "application/vnd.android.package-archive"),
        )
    }

    @Test fun fileNameStripsUrlFragmentHandlesRootUrlAndSanitizesTraversal() {
        assertEquals(
            "archive.zip",
            DownloadFiles.name("https://example.com/archive.zip#download", null, "application/zip"),
        )
        assertEquals(
            "downloadfile.zip",
            DownloadFiles.name("https://example.com", null, "application/zip"),
        )
        assertEquals(
            "downloadfile.zip",
            DownloadFiles.name("https://example.com/dl", "attachment; filename=\"..\"", "application/zip"),
        )
        val sanitized = DownloadFiles.name("https://example.com/dl", "attachment; filename=\"..\\evil.apk\"", "application/vnd.android.package-archive")
        assertFalse('\\' in sanitized)
        assertFalse('/' in sanitized)
    }

    // --- DownloadDataUrl ---

    @Test fun dataUrlDoesNotMisclassifyPlainBodyContainingBase64Marker() {
        val out = ByteArrayOutputStream()
        val url = "data:text/plain,flag;base64=false"
        assertEquals(true, DownloadDataUrl.write(url, out))
        assertEquals("flag;base64=false", out.toString(Charsets.UTF_8.name()))
    }

    @Test fun dataUrlDecodesPercentEncodedMultiByteUtf8AndPreservesPlus() {
        val out = ByteArrayOutputStream()
        val url = "data:text/plain,%E4%B8%AD%E6%96%87+a%20b%21"
        assertEquals(true, DownloadDataUrl.write(url, out))
        assertEquals("中文+a b!", out.toString(Charsets.UTF_8.name()))
    }

    @Test fun dataUrlMimeStripsParametersAndHandlesUppercaseBase64() {
        assertEquals("text/plain", DownloadDataUrl.mime("data:text/plain;charset=utf-8;base64,SGVsbG8="))
        assertEquals("image/png", DownloadDataUrl.mime("data:IMAGE/PNG;BASE64,iVBORw0KGgo="))
    }

    @Test fun dataUrlWritesLargeBase64PayloadWithWhitespace() {
        val original = ByteArray(4096) { (it % 251).toByte() }
        val encoded = Base64.getMimeEncoder(76, "\n".toByteArray()).encodeToString(original)
        val out = ByteArrayOutputStream()
        assertEquals(true, DownloadDataUrl.write("data:application/octet-stream;base64,$encoded", out))
        assertArrayEquals(original, out.toByteArray())
    }
}
