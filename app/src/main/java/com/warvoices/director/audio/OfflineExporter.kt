package com.warvoices.director.audio

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import com.warvoices.director.engine.DirectorConfig
import com.warvoices.director.engine.INTERNAL_SR
import com.warvoices.director.engine.Manifest
import com.warvoices.director.engine.MixEngine
import com.warvoices.director.engine.SpeechDirector
import com.warvoices.director.engine.linToDb
import java.io.BufferedOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class ExportRequest(
    val minutes: Double,
    val seed: Long,
    val directorCfg: DirectorConfig,
    val bedSource: String?,
    val speechVol: Float,
    val bedVol: Float,
    val fileBaseName: String,
)

data class ExportSummary(
    val audioDisplayPath: String,
    val transcriptDisplayPath: String,
    val durationS: Double,
    val speechesPlayed: Int,
    val rmsDbfs: Float,
    val peakDbfs: Float,
)

fun runOfflineExport(
    context: Context,
    pack: PackSource,
    manifest: Manifest,
    req: ExportRequest,
    cancelFlag: AtomicBoolean,
    onProgress: (Float) -> Unit,
): ExportSummary {
    val totalFrames = (req.minutes.coerceIn(0.5, 180.0) * 60.0 * INTERNAL_SR).toLong()
    val dataBytes = totalFrames * 4L // stereo 16-bit PCM

    val bed = req.bedSource?.let { runCatching { openBedSource(context, it) }.getOrNull() }
    val director = SpeechDirector(manifest, req.directorCfg)
    val mix = MixEngine(bed, req.speechVol, req.bedVol, bed != null)

    val safeName = req.fileBaseName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "voices_export" }
    val wavName = if (safeName.endsWith(".wav", true)) safeName else "$safeName.wav"
    val txtName = wavName.substringBeforeLast('.') + ".transcript.txt"

    val resolver = context.contentResolver
    val wavValues = ContentValues().apply {
        put(MediaStore.Audio.Media.DISPLAY_NAME, wavName)
        put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
        put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/VoicesOfWar")
        put(MediaStore.Audio.Media.IS_PENDING, 1)
    }
    val wavUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, wavValues)
        ?: error("Failed to create MediaStore entry for $wavName")

    val transcriptLines = ArrayList<String>()
    transcriptLines.add("# war-voices-director export | seed=${req.seed} | duration=${String.format("%.1f", req.minutes * 60.0)}s")

    var peakLin = 0f
    var sumSq = 0.0
    var speechesPlayed = 0
    val frameOut = FloatArray(2)
    val pcmChunk = ByteBuffer.allocate(4096 * 4).order(ByteOrder.LITTLE_ENDIAN)

    try {
        resolver.openOutputStream(wavUri)?.use { rawOut ->
            val out = BufferedOutputStream(rawOut, 65536)
            writeWavHeader(out, dataBytes)

            var frameIdx = 0L
            while (frameIdx < totalFrames) {
                if (frameIdx % 8192L == 0L) {
                    if (cancelFlag.get()) error("Export cancelled")
                    onProgress((frameIdx.toDouble() / totalFrames.coerceAtLeast(1L)).toFloat().coerceIn(0f, 0.98f))
                }

                if (mix.isSpeechFinished()) {
                    val startS = frameIdx.toDouble() / INTERNAL_SR
                    val ev = director.nextSpeech()
                    val sp = ev.speech
                    val stereo = decodeClipStereo48k(context, pack, sp.clipPath)
                    mix.loadSpeechBuffer(stereo, ev.postGapMs)
                    speechesPlayed++

                    val hdrTag = when {
                        sp.isNarration() -> "=== NARRATOR ==="
                        sp.isVictory() -> "=== VICTORY — ${sp.faction.uppercase()} ==="
                        else -> "=== ${sp.faction.uppercase()} ==="
                    }
                    transcriptLines.add(formatTimestampLine(startS, hdrTag, "${sp.operation} — ${sp.map} (${sp.language}, ${sp.role.displayName})"))
                    for (cue in sp.cues) {
                        val cueT = startS + cue.startS
                        if (cueT < req.minutes * 60.0) {
                            val orig = cue.originalText?.trim().orEmpty()
                            if (orig.isNotEmpty() && orig != cue.text.trim()) {
                                transcriptLines.add(formatTimestampLine(cueT, sp.faction, orig))
                                transcriptLines.add("           [EN] ${cue.text}")
                            } else {
                                transcriptLines.add(formatTimestampLine(cueT, sp.faction, cue.text))
                            }
                        }
                    }
                }

                mix.nextFrame48k(frameOut)
                var l = frameOut[0]
                var r = frameOut[1]
                val remain = totalFrames - frameIdx
                if (remain < 1440L) {
                    val g = remain.toFloat() / 1440.0f
                    l *= g
                    r *= g
                }
                peakLin = max(peakLin, max(abs(l), abs(r)))
                sumSq += (l * l + r * r).toDouble()

                val il = (l.coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
                val ir = (r.coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
                pcmChunk.putShort(il)
                pcmChunk.putShort(ir)
                if (!pcmChunk.hasRemaining()) {
                    out.write(pcmChunk.array(), 0, pcmChunk.position())
                    pcmChunk.clear()
                }
                frameIdx++
            }
            if (pcmChunk.position() > 0) {
                out.write(pcmChunk.array(), 0, pcmChunk.position())
            }
            out.flush()
        } ?: error("Failed to open output stream for $wavName")

        wavValues.clear()
        wavValues.put(MediaStore.Audio.Media.IS_PENDING, 0)
        resolver.update(wavUri, wavValues, null, null)

        val txtValues = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, txtName)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/VoicesOfWar")
        }
        val txtUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, txtValues)
        if (txtUri != null) {
            resolver.openOutputStream(txtUri)?.bufferedWriter(Charsets.UTF_8)?.use { w ->
                for (line in transcriptLines) {
                    w.write(line)
                    w.newLine()
                }
            }
        }

        onProgress(1f)
        val rmsLin = sqrt(sumSq / max(1L, totalFrames * 2L).toDouble()).toFloat()
        return ExportSummary(
            audioDisplayPath = "Music/VoicesOfWar/$wavName",
            transcriptDisplayPath = "Downloads/VoicesOfWar/$txtName",
            durationS = totalFrames.toDouble() / INTERNAL_SR,
            speechesPlayed = speechesPlayed,
            rmsDbfs = linToDb(rmsLin),
            peakDbfs = linToDb(peakLin),
        )
    } catch (t: Throwable) {
        resolver.delete(wavUri, null, null)
        throw t
    } finally {
        mix.close()
    }
}

private fun formatTimestampLine(timeS: Double, label: String, text: String): String {
    val mins = (timeS / 60.0).toInt()
    val secs = timeS - mins * 60.0
    return String.format("[%02d:%04.1f] <%s> %s", mins, secs, label, text)
}

private fun writeWavHeader(out: OutputStream, dataBytes: Long) {
    val totalSize = 36L + dataBytes
    val hdr = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
    hdr.put("RIFF".toByteArray(Charsets.US_ASCII))
    hdr.putInt(totalSize.toInt())
    hdr.put("WAVE".toByteArray(Charsets.US_ASCII))
    hdr.put("fmt ".toByteArray(Charsets.US_ASCII))
    hdr.putInt(16) // PCM chunk size
    hdr.putShort(1) // AudioFormat PCM
    hdr.putShort(2) // Channels
    hdr.putInt(INTERNAL_SR)
    hdr.putInt(INTERNAL_SR * 4) // ByteRate
    hdr.putShort(4) // BlockAlign
    hdr.putShort(16) // BitsPerSample
    hdr.put("data".toByteArray(Charsets.US_ASCII))
    hdr.putInt(dataBytes.toInt())
    out.write(hdr.array())
}
