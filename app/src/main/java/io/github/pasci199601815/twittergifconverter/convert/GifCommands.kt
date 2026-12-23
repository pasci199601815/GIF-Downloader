package io.github.pasci199601815.twittergifconverter.convert

import io.github.pasci199601815.twittergifconverter.settings.FrameRate
import io.github.pasci199601815.twittergifconverter.settings.Quality
import io.github.pasci199601815.twittergifconverter.settings.Settings
import java.io.File

data class VideoInfo(val frameRate: Double?, val durationMs: Long?)

/** Builds the ffmpeg passes that turn a video into a GIF. */
object GifCommands {
    /** Viewers slow down GIFs with a frame delay below 2/100 s, so 50 fps is the usable maximum. */
    const val MAX_FPS = 50

    fun build(input: File, output: File, palette: File, settings: Settings, source: VideoInfo): List<List<String>> {
        val filters = listOfNotNull(
            fpsFilter(settings.frameRate, source.frameRate),
            scaleFilter(settings.quality),
        ).joinToString(",")
        val start = listOf("-hide_banner", "-y", "-i", input.path)
        val end = listOf("-an", "-loop", "0", output.path)

        if (settings.quality == Quality.BEST) {
            // A fresh 256-colour palette per frame, streamed so long clips do not fill the memory.
            val graph = "$filters,split[a][b];[a]palettegen=stats_mode=single[p];[b][p]paletteuse=new=1:$DITHER"
            return listOf(start + listOf("-filter_complex", graph) + end)
        }

        val colors = if (settings.quality == Quality.SMALL) 128 else 256
        return listOf(
            start + listOf("-vf", "$filters,palettegen=max_colors=$colors", "-update", "1", "-frames:v", "1", palette.path),
            start + listOf(
                "-i", palette.path,
                "-filter_complex", "$filters[v];[v][1:v]paletteuse=$DITHER:diff_mode=rectangle",
            ) + end,
        )
    }

    private fun fpsFilter(choice: FrameRate, sourceFps: Double?): String? {
        val limit = choice.fps ?: MAX_FPS
        // Never add frames: a slower source keeps its own timing.
        if (sourceFps != null && sourceFps <= limit) return null
        return "fps=$limit"
    }

    private fun scaleFilter(quality: Quality): String {
        val size = if (quality == Quality.SMALL) "w='min(480,iw)':h=-1" else "w=iw:h=ih"
        return "scale=$size:flags=lanczos+accurate_rnd+full_chroma_int,format=bgra"
    }

    private const val DITHER = "dither=bayer:bayer_scale=5"
}
