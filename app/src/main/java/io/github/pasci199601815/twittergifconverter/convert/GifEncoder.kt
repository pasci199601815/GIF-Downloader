package io.github.pasci199601815.twittergifconverter.convert

import com.antonkarpenko.ffmpegkit.FFmpegKit
import com.antonkarpenko.ffmpegkit.FFprobeKit
import com.antonkarpenko.ffmpegkit.ReturnCode
import io.github.pasci199601815.twittergifconverter.ConversionError
import io.github.pasci199601815.twittergifconverter.ConversionException
import io.github.pasci199601815.twittergifconverter.settings.Settings
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

fun interface GifEncoder {
    suspend fun encode(input: File, output: File, settings: Settings, onProgress: (Int) -> Unit)
}

class FfmpegGifEncoder : GifEncoder {
    override suspend fun encode(input: File, output: File, settings: Settings, onProgress: (Int) -> Unit) {
        val source = withContext(Dispatchers.IO) { probe(input) }
        val palette = File(output.path + ".palette.png")
        try {
            val passes = GifCommands.build(input, output, palette, settings, source)
            passes.forEachIndexed { index, arguments ->
                run(arguments) { timeMs ->
                    if (index == passes.lastIndex && source.durationMs != null && source.durationMs > 0) {
                        onProgress((timeMs * 100 / source.durationMs).toInt().coerceIn(0, 100))
                    }
                }
            }
        } finally {
            palette.delete()
        }
    }

    private suspend fun run(arguments: List<String>, onTime: (Long) -> Unit) {
        val succeeded = suspendCancellableCoroutine { continuation ->
            val session = FFmpegKit.executeWithArgumentsAsync(
                arguments.toTypedArray(),
                { continuation.resume(ReturnCode.isSuccess(it.returnCode)) },
                null,
                { onTime(it.time.toLong()) },
            )
            continuation.invokeOnCancellation { FFmpegKit.cancel(session.sessionId) }
        }
        if (!succeeded) throw ConversionException(ConversionError.CONVERT)
    }

    private fun probe(input: File): VideoInfo {
        val info = FFprobeKit.getMediaInformation(input.path).mediaInformation
            ?: throw ConversionException(ConversionError.CONVERT)
        val video = info.streams.find { it.type == "video" } ?: throw ConversionException(ConversionError.CONVERT)
        return VideoInfo(
            frameRate = parseRate(video.averageFrameRate) ?: parseRate(video.realFrameRate),
            durationMs = info.duration?.toDoubleOrNull()?.let { (it * 1000).toLong() },
        )
    }
}

/** Parses ffprobe rates such as `30000/1001`; `0/0` means unknown. */
internal fun parseRate(value: String?): Double? {
    val parts = value?.split("/")?.map { it.toDoubleOrNull() ?: return null } ?: return null
    val rate = if (parts.size == 2) parts[0] / parts[1] else parts[0]
    return rate.takeIf { it.isFinite() && it > 0 }
}
