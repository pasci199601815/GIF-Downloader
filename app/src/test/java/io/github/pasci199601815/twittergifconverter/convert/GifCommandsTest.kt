package io.github.pasci199601815.twittergifconverter.convert

import io.github.pasci199601815.twittergifconverter.settings.FrameRate
import io.github.pasci199601815.twittergifconverter.settings.Quality
import io.github.pasci199601815.twittergifconverter.settings.Settings
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GifCommandsTest {
    private val input = File("in.mp4")
    private val output = File("out.gif")
    private val palette = File("palette.png")

    private fun build(settings: Settings = Settings(), fps: Double? = 30.0) =
        GifCommands.build(input, output, palette, settings, VideoInfo(fps, 1_000))

    @Test
    fun `best quality uses one pass with a palette per frame`() {
        val command = build().single().joinToString(" ")
        assertTrue(command, "palettegen=stats_mode=single" in command)
        assertTrue(command, "paletteuse=new=1" in command)
        assertTrue(command, "w=iw:h=ih" in command)
        assertTrue(command, command.endsWith("-loop 0 out.gif"))
    }

    @Test
    fun `balanced and small quality use a palette pass first`() {
        listOf(Quality.BALANCED to "max_colors=256", Quality.SMALL to "max_colors=128").forEach { (quality, colors) ->
            val (first, second) = build(Settings(quality = quality))
            assertTrue(first.any { colors in it })
            assertEquals(palette.path, first.last())
            assertTrue(palette.path in second)
            assertEquals(output.path, second.last())
        }
    }

    @Test
    fun `small quality limits the width in both passes`() {
        build(Settings(quality = Quality.SMALL)).forEach { pass -> assertTrue(pass.any { "min(480,iw)" in it }) }
    }

    @Test
    fun `original frame rate is untouched up to 50 fps`() {
        listOf(10.0, 29.97, 50.0).forEach { assertFalse(build(fps = it).single().any { arg -> "fps=" in arg }) }
        listOf(60.0, null).forEach { assertTrue(build(fps = it).single().any { arg -> "fps=50" in arg }) }
    }

    @Test
    fun `fixed frame rate only ever removes frames`() {
        val settings = Settings(frameRate = FrameRate.FPS_20)
        assertTrue(build(settings, fps = 30.0).single().any { "fps=20" in it })
        assertFalse(build(settings, fps = 12.0).single().any { "fps=" in it })
    }

    @Test
    fun `parses ffprobe frame rates`() {
        assertEquals(29.97, parseRate("30000/1001")!!, 0.001)
        assertEquals(25.0, parseRate("25")!!, 0.0)
        listOf(null, "", "0/0", "N/A", "0/1").forEach { assertNull(it, parseRate(it)) }
    }
}
