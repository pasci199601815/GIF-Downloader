package io.github.pasci199601815.twittergifconverter

import android.net.Uri
import io.github.pasci199601815.twittergifconverter.convert.GifEncoder
import io.github.pasci199601815.twittergifconverter.post.PostApi
import io.github.pasci199601815.twittergifconverter.save.GifStore
import io.github.pasci199601815.twittergifconverter.settings.Settings
import java.io.File
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class Stage { LOOKUP, DOWNLOAD, CONVERT }

/** Link in, saved GIFs out. */
class GifPipeline(
    private val api: PostApi,
    private val encoder: GifEncoder,
    private val store: GifStore,
    private val cacheDir: File,
) {
    private val encoding = Mutex()

    suspend fun run(link: String, settings: Settings, onProgress: (Stage, Int?) -> Unit): List<Uri> {
        onProgress(Stage.LOOKUP, null)
        store.checkFolder(settings.folder)
        val post = api.getPost(api.resolvePostId(link))

        return post.gifUrls.mapIndexed { index, url ->
            val suffix = if (post.gifUrls.size > 1) "_${index + 1}" else ""
            val name = "${post.author}_${post.id}$suffix"
            val video = File.createTempFile(name, ".mp4", cacheDir)
            val gif = File(video.path.removeSuffix(".mp4") + ".gif")
            try {
                onProgress(Stage.DOWNLOAD, 0)
                api.download(url, video) { onProgress(Stage.DOWNLOAD, it) }
                onProgress(Stage.CONVERT, null)
                encoding.withLock {
                    encoder.encode(video, gif, settings) { onProgress(Stage.CONVERT, it) }
                }
                store.save(gif, "$name.gif", settings.folder)
            } finally {
                video.delete()
                gif.delete()
            }
        }
    }
}
