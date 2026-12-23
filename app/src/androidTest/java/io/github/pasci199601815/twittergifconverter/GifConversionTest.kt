package io.github.pasci199601815.twittergifconverter

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.antonkarpenko.ffmpegkit.FFprobeKit
import io.github.pasci199601815.twittergifconverter.convert.FfmpegGifEncoder
import io.github.pasci199601815.twittergifconverter.save.GifStore
import io.github.pasci199601815.twittergifconverter.settings.FrameRate
import io.github.pasci199601815.twittergifconverter.settings.Quality
import io.github.pasci199601815.twittergifconverter.settings.Settings
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Real ffmpeg and real MediaStore. The clip is 640x360 at 30 fps and lasts one second. */
@RunWith(AndroidJUnit4::class)
class GifConversionTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clip = File(context.cacheDir, "clip.mp4")
    private val gif = File(context.cacheDir, "clip.gif")

    @Before
    fun copyClip() {
        InstrumentationRegistry.getInstrumentation().context.assets.open("clip.mp4").use { input ->
            clip.outputStream().use { input.copyTo(it) }
        }
    }

    @After
    fun cleanUp() {
        clip.delete()
        gif.delete()
    }

    @Test
    fun bestQualityKeepsSizeAndFrameRate() {
        encode(Settings())
        assertGif(width = 640, height = 360, frames = 30)
    }

    @Test
    fun balancedQualityKeepsSize() {
        encode(Settings(quality = Quality.BALANCED, frameRate = FrameRate.FPS_25))
        assertGif(width = 640, height = 360, frames = 25)
    }

    @Test
    fun smallQualityShrinksTheGif() {
        encode(Settings(quality = Quality.SMALL, frameRate = FrameRate.FPS_10))
        assertGif(width = 480, height = 270, frames = 10)
    }

    @Test
    fun reportsProgress() {
        val last = AtomicInteger(-1)
        runBlocking { FfmpegGifEncoder().encode(clip, gif, Settings()) { last.set(it) } }
        assertTrue("Progress was ${last.get()}", last.get() in 1..100)
    }

    @Test
    fun rejectsABrokenVideo() {
        clip.writeText("not a video")
        try {
            encode(Settings())
        } catch (e: ConversionException) {
            assertEquals(ConversionError.CONVERT, e.error)
            return
        }
        fail("Expected an error")
    }

    @Test
    fun savesAnAnimatedGifToPictures() {
        encode(Settings())
        val uri = runBlocking { GifStore(context).save(gif, "instrumented_test.gif", folder = null) }
        try {
            val columns = arrayOf(
                MediaStore.Images.Media.RELATIVE_PATH,
                MediaStore.Images.Media.MIME_TYPE,
                MediaStore.Images.Media.IS_PENDING,
                MediaStore.Images.Media.SIZE,
            )
            context.contentResolver.query(uri, columns, null, null)!!.use {
                assertTrue(it.moveToFirst())
                assertEquals("Pictures/Twitter GIFs/", it.getString(0))
                assertEquals("image/gif", it.getString(1))
                assertEquals(0, it.getInt(2))
                assertEquals(gif.length(), it.getLong(3))
            }
            assertTrue(decode(uri) is AnimatedImageDrawable)
        } finally {
            context.contentResolver.delete(uri, null, null)
        }
    }

    @Test
    fun reportsAMissingFolder() {
        val gone = "content://com.android.externalstorage.documents/tree/primary%3Agone"
        try {
            runBlocking { GifStore(context).checkFolder(gone) }
        } catch (e: ConversionException) {
            assertEquals(ConversionError.FOLDER, e.error)
            return
        }
        fail("Expected an error")
    }

    private fun encode(settings: Settings) = runBlocking { FfmpegGifEncoder().encode(clip, gif, settings) {} }

    private fun decode(uri: Uri) =
        ImageDecoder.decodeDrawable(ImageDecoder.createSource(context.contentResolver, uri))

    private fun assertGif(width: Long, height: Long, frames: Int) {
        val info = FFprobeKit.getMediaInformationFromCommand(
            "-v error -print_format json -show_format -show_streams -count_packets ${gif.path}",
        ).mediaInformation
        val video = info.streams.single()
        assertEquals("gif", info.format)
        assertEquals(width, video.width)
        assertEquals(height, video.height)
        assertEquals(frames.toString(), video.getStringProperty("nb_read_packets"))
        assertEquals(1.0, info.duration.toDouble(), 0.05)
        assertFalse("Palette file is left", File(gif.path + ".palette.png").exists())
    }
}
