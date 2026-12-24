package io.github.pasci199601815.gifdownloader.post

import io.github.pasci199601815.gifdownloader.ConversionError
import io.github.pasci199601815.gifdownloader.ConversionException
import java.io.File
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

data class Post(val id: String, val author: String, val postedAt: Instant?, val gifUrls: List<String>)

/** Looks posts up through fxtwitter, then vxtwitter, because X has no open API for this. */
class PostApi(
    private val http: OkHttpClient,
    private val fxApi: String,
    private val vxApi: String,
    private val userAgent: String,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun resolvePostId(link: String): String {
        PostLink.findPostId(link)?.let { return it }
        val shortLink = PostLink.findShortLink(link) ?: throw ConversionException(ConversionError.BAD_LINK)
        val target = try {
            // Only the redirect target is needed, so X itself is never contacted.
            withContext(Dispatchers.IO) {
                val client = http.newBuilder().followRedirects(false).build()
                client.newCall(request(shortLink)).execute().use { it.header("Location") }
            }
        } catch (e: IOException) {
            throw ConversionException(ConversionError.NETWORK, e)
        }
        return target?.let(PostLink::findPostId) ?: throw ConversionException(ConversionError.BAD_LINK)
    }

    suspend fun getPost(id: String): Post {
        val post = try {
            fromFx(id)
        } catch (first: ConversionException) {
            try {
                fromVx(id)
            } catch (second: ConversionException) {
                // "Not found" from either service says more than the other one being unreachable.
                throw if (first.error == ConversionError.POST_UNAVAILABLE) first else second
            }
        }
        if (post.gifUrls.isEmpty()) throw ConversionException(ConversionError.NO_GIF)
        return post
    }

    suspend fun download(url: String, target: File, onProgress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        try {
            http.newCall(request(url)).execute().use { response ->
                if (!response.isSuccessful) throw ConversionException(ConversionError.DOWNLOAD)
                val total = response.body.contentLength()
                response.body.byteStream().use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            if (total > 0) onProgress((done * 100 / total).toInt())
                        }
                    }
                }
            }
        } catch (e: IOException) {
            throw ConversionException(ConversionError.NETWORK, e)
        }
    }

    private suspend fun fromFx(id: String): Post {
        val tweet = fetch<FxResponse>("$fxApi/status/$id").tweet
            ?: throw ConversionException(ConversionError.POST_UNAVAILABLE)
        return Post(
            id,
            tweet.author.name,
            tweet.postedAt?.let(Instant::ofEpochSecond),
            tweet.media?.all.orEmpty().filter { it.type == GIF }.map { it.url },
        )
    }

    private suspend fun fromVx(id: String): Post {
        val tweet = fetch<VxResponse>("$vxApi/Twitter/status/$id")
        return Post(
            id,
            tweet.author,
            tweet.postedAt?.let(Instant::ofEpochSecond),
            tweet.media.filter { it.type == GIF }.map { it.url },
        )
    }

    private suspend inline fun <reified T> fetch(url: String): T = withContext(Dispatchers.IO) {
        try {
            http.newCall(request(url)).execute().use { response ->
                if (response.code in UNAVAILABLE_CODES) {
                    throw ConversionException(ConversionError.POST_UNAVAILABLE)
                }
                if (!response.isSuccessful) throw ConversionException(ConversionError.SERVICE)
                json.decodeFromString<T>(response.body.string())
            }
        } catch (e: SerializationException) {
            throw ConversionException(ConversionError.SERVICE, e)
        } catch (e: IOException) {
            throw ConversionException(ConversionError.NETWORK, e)
        }
    }

    private fun request(url: String) = Request.Builder().url(url).header("User-Agent", userAgent).build()

    @Serializable
    private data class FxResponse(val tweet: FxTweet? = null)

    @Serializable
    private data class FxTweet(
        val author: FxAuthor,
        @SerialName("created_timestamp") val postedAt: Long? = null,
        val media: FxMedia? = null,
    )

    @Serializable
    private data class FxAuthor(@SerialName("screen_name") val name: String)

    @Serializable
    private data class FxMedia(val all: List<Media> = emptyList())

    @Serializable
    private data class VxResponse(
        @SerialName("user_screen_name") val author: String,
        @SerialName("date_epoch") val postedAt: Long? = null,
        @SerialName("media_extended") val media: List<Media> = emptyList(),
    )

    @Serializable
    private data class Media(val type: String, val url: String)

    private companion object {
        const val GIF = "gif"
        val UNAVAILABLE_CODES = setOf(401, 404)
    }
}
