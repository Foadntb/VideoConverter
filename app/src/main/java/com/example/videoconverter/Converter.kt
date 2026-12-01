package com.example.videoconverter

import android.content.Context
import android.net.Uri
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.LogCallback
import com.arthenica.ffmpegkit.ReturnCode
import com.arthenica.ffmpegkit.StatisticsCallback
import java.io.File

data class OutFormat(
    val label: String,
    val ext: String,
    val mime: String,
    val args: List<String>
)

val FORMATS = listOf(
    OutFormat(
        "MP4 (H.264 + AAC)", "mp4", "video/mp4",
        listOf("-c:v", "h264_mediacodec", "-b:v", "5M", "-c:a", "aac", "-b:a", "128k", "-movflags", "+faststart")
    ),
    OutFormat(
        "MKV (H.264 + AAC)", "mkv", "video/x-matroska",
        listOf("-c:v", "h264_mediacodec", "-b:v", "5M", "-c:a", "aac", "-b:a", "128k")
    ),
    OutFormat(
        "WebM (VP8 + Opus)", "webm", "video/webm",
        listOf("-c:v", "libvpx", "-b:v", "2M", "-c:a", "libopus", "-b:a", "128k")
    ),
    OutFormat(
        "AVI (MPEG-4 + MP3)", "avi", "video/x-msvideo",
        listOf("-c:v", "mpeg4", "-q:v", "5", "-c:a", "libmp3lame", "-q:a", "4")
    ),
    OutFormat(
        "MP3 (audio only)", "mp3", "audio/mpeg",
        listOf("-vn", "-c:a", "libmp3lame", "-q:a", "2")
    )
)

object Converter {

    /**
     * Converts [input] to [format] and writes the result to [output].
     * Runs asynchronously. Callbacks may arrive on a background thread.
     * onProgress: 0f..1f, or null when unknown / finished.
     */
    fun convert(
        context: Context,
        input: Uri,
        output: Uri,
        format: OutFormat,
        onProgress: (Float?) -> Unit,
        onDone: (String) -> Unit
    ) {
        val app = context.applicationContext
        val inputSaf = FFmpegKitConfig.getSafParameterForRead(app, input)
        if (inputSaf == null) {
            onDone("Cannot open the input file.")
            return
        }

        val tmp = File(app.cacheDir, "convert_tmp.${format.ext}")
        if (tmp.exists()) tmp.delete()

        Thread {
            // Total duration, used for the progress bar.
            val durationMs: Long = try {
                val info = FFprobeKit.getMediaInformation(inputSaf)
                val seconds = info.mediaInformation?.duration?.toDoubleOrNull() ?: 0.0
                (seconds * 1000).toLong()
            } catch (e: Exception) {
                0L
            }

            val args = buildList {
                add("-y")
                add("-i")
                add(inputSaf)
                addAll(format.args)
                add(tmp.absolutePath)
            }.toTypedArray()

            FFmpegKit.executeWithArgumentsAsync(
                args,
                FFmpegSessionCompleteCallback { session ->
                    val rc = session.returnCode
                    when {
                        ReturnCode.isSuccess(rc) -> {
                            try {
                                app.contentResolver.openOutputStream(output)?.use { out ->
                                    tmp.inputStream().use { it.copyTo(out) }
                                }
                                onProgress(null)
                                onDone("Done. File saved.")
                            } catch (e: Exception) {
                                onDone("Conversion finished but saving failed: ${e.message}")
                            }
                        }
                        ReturnCode.isCancel(rc) -> onDone("Cancelled.")
                        else -> {
                            val logs = session.allLogsAsString ?: ""
                            onDone("Failed (code $rc).\n" + logs.takeLast(500))
                        }
                    }
                    tmp.delete()
                },
                LogCallback { },
                StatisticsCallback { stats ->
                    if (durationMs > 0) {
                        val p = stats.time.toFloat() / durationMs.toFloat()
                        onProgress(p.coerceIn(0f, 1f))
                    }
                }
            )
        }.start()
    }
}
