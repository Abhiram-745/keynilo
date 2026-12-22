package org.example.safetykeyboard

/** The offline flavour has no internet permission, so there is nothing to check links with. */
object UrlChecker {
    const val AVAILABLE = false

    @Suppress("RedundantSuspendModifier", "UNUSED_PARAMETER")
    suspend fun isDangerous(link: String): Boolean? = null
}
