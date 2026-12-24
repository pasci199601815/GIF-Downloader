package io.github.pasci199601815.gifdownloader.post

/**
 * Finds the post in shared text. Any host is accepted because x.com mirrors (fxtwitter.com,
 * vxtwitter.com, goyimx.com, ...) come and go, but all keep the `/status/<id>` path.
 */
object PostLink {
    private const val HOST = """(?:https?://)?(?:[\w-]+\.)+[a-zA-Z]{2,}(?::\d+)?"""
    private val status = Regex("""$HOST(?:/[^\s/?#]+)*?/status(?:es)?/(\d{1,19})(?!\d)""", RegexOption.IGNORE_CASE)
    private val short = Regex("""\b(?:https?://)?t\.co/(\w+)""", RegexOption.IGNORE_CASE)

    fun findPostId(text: String): String? = status.find(text)?.groupValues?.get(1)

    fun findShortLink(text: String): String? =
        short.find(text)?.let { "https://t.co/${it.groupValues[1]}" }

    fun toPost(id: String) = "https://x.com/i/status/$id"

    fun isSupported(text: String): Boolean = findPostId(text) != null || findShortLink(text) != null
}
