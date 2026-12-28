package app.safetykeyboard.web

/** The browsers that [PageGuard] knows. res/xml/page_guard.xml has the same names, and a test compares the two. */
object Browsers {
    val ids = setOf(
        "com.android.chrome", "com.chrome.beta", "com.sec.android.app.sbrowser", "org.mozilla.firefox", "org.mozilla.focus", "com.microsoft.emmx",
        "com.brave.browser", "com.opera.browser", "com.opera.mini.native", "com.duckduckgo.mobile.android", "com.vivaldi.browser",
        "com.mi.globalbrowser", "com.android.browser", "com.ecosia.android", "com.kiwibrowser.browser",
    )

    /** What they call the box with the address. Written with ":id/" in front, which nothing on a web page can have. */
    internal val address = setOf("url_bar", "location_bar_edit_text", "mozac_browser_toolbar_url_view", "ADDRESSBAR_URL", "url_field", "omnibarTextInput")
}

/** Sites that the person wants to see anyway. In memory only, so that nobody is asked twice in a row. */
internal object Trusted {
    private val hosts = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    operator fun contains(host: String) = host.isNotEmpty() && host in hosts
    operator fun plusAssign(host: String) {
        hosts += host
    }
    fun clear() = hosts.clear()
}
