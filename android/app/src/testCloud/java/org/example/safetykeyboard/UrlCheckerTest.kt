package org.example.safetykeyboard

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Examples from Google's "URLs and Hashing" page. Run with: ./gradlew testCloudDebugUnitTest */
class UrlCheckerTest {
    @Test
    fun buildsTheExpressionsGoogleExpects() {
        assertEquals(
            setOf(
                "a.b.com/1/2.html?param=1", "a.b.com/1/2.html", "a.b.com/", "a.b.com/1/",
                "b.com/1/2.html?param=1", "b.com/1/2.html", "b.com/", "b.com/1/",
            ),
            UrlChecker.expressions("http://a.b.com/1/2.html?param=1").toSet(),
        )
        assertEquals(setOf("1.2.3.4/1/", "1.2.3.4/"), UrlChecker.expressions("http://1.2.3.4/1/").toSet())
        assertEquals(10, UrlChecker.expressions("http://a.b.c.d.e.f.com/1.html").size)
        assertEquals(listOf("example.com/"), UrlChecker.expressions("Example.com#top"))
    }

    @Test
    fun comparesFullHashes() {
        val bad = UrlChecker.sha256("bad.example/")
        val json = """{"fullHashes":[{"fullHash":"${Base64.getEncoder().encodeToString(bad)}"}],"cacheDuration":"300s"}"""
        assertTrue(UrlChecker.listed(json, listOf(bad)))
        assertFalse(UrlChecker.listed(json, listOf(UrlChecker.sha256("good.example/"))))
        assertFalse(UrlChecker.listed("{}", listOf(bad)))
    }
}
