package com.warvoices.director.audio

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.documentfile.provider.DocumentFile
import com.warvoices.director.BuildConfig
import com.warvoices.director.engine.BedAnalysis
import com.warvoices.director.engine.INTERNAL_SR
import com.warvoices.director.engine.Manifest
import com.warvoices.director.engine.StereoBedSource
import com.warvoices.director.engine.analyzeBedStream
import com.warvoices.director.engine.formatBedLabel
import java.io.IOException
import java.nio.ByteOrder
import kotlin.math.floor
import kotlin.math.min

data class BedItem(
    val source: String,
    val label: String,
    val isBundled: Boolean,
)

private val BED_EXTENSIONS = setOf("opus", "ogg", "flac", "wav", "mp3", "m4a")

sealed class PackSource {
    data object BundledAssets : PackSource()
    data class SafFolder(val treeUri: Uri) : PackSource()
}

fun hasBundledManifest(context: Context): Boolean {
    if (!BuildConfig.HAS_BUNDLED_AUDIO) return false
    return runCatching {
        context.assets.open("manifest.json").use { true }
    }.getOrDefault(false)
}

fun scanBundledBeds(context: Context): List<BedItem> {
    if (!BuildConfig.HAS_BUNDLED_AUDIO) return emptyList()
    val names = runCatching { context.assets.list("beds")?.toList().orEmpty() }.getOrDefault(emptyList())
    return names.filter { name ->
        name.substringAfterLast('.', "").lowercase() in BED_EXTENSIONS
    }.sortedBy { it.lowercase() }.map { name ->
        val path = "beds/$name"
        BedItem(source = path, label = formatBedLabel(path), isBundled = true)
    }
}

fun loadManifest(context: Context, pack: PackSource): Manifest {
    return when (pack) {
        PackSource.BundledAssets -> {
            val raw = context.assets.open("manifest.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            Manifest.parseJson(raw)
        }
        is PackSource.SafFolder -> {
            val root = DocumentFile.fromTreeUri(context, pack.treeUri)
                ?: throw IOException("Cannot open selected folder")
            val mf = root.findFile("manifest.json")
                ?: throw IOException("Folder does not contain manifest.json")
            val raw = context.contentResolver.openInputStream(mf.uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: throw IOException("Failed to read manifest.json from selected folder")
            Manifest.parseJson(raw)
        }
    }
}

fun decodeClipStereo48k(context: Context, pack: PackSource, relClipPath: String): FloatArray {
    return when (pack) {
        PackSource.BundledAssets -> decodeAssetStereo48k(context, relClipPath)
        is PackSource.SafFolder -> {
            val root = DocumentFile.fromTreeUri(context, pack.treeUri)
                ?: throw IOException("Cannot open custom pack folder")
            val doc = resolveRelativeDocument(root, relClipPath)
                ?: throw IOException("Missing clip in custom pack: $relClipPath")
            decodeUriStereo48k(context, doc.uri)
        }
    }
}

private fun resolveRelativeDocument(root: DocumentFile, relPath: String): DocumentFile? {
    var cur: DocumentFile? = root
    val parts = relPath.replace('\\', '/').split('/').filter { it.isNotEmpty() }
    for (part in parts) {
        cur = cur?.findFile(part) ?: return null
    }
    return cur
}

private fun selectAudioTrack(extractor: MediaExtractor): Int? {
    for (i in 0 until extractor.trackCount) {
        val fmt = extractor.getTrackFormat(i)
        val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
        if (mime.startsWith("audio/")) return i
    }
    return null
}

private fun decodeFromExtractorStereo48k(extractor: MediaExtractor, label: String): FloatArray {
    var codec: MediaCodec? = null
    try {
        val trackIdx = selectAudioTrack(extractor)
            ?: throw IOException("No audio track found in $label")
        extractor.selectTrack(trackIdx)
        val inFormat = extractor.getTrackFormat(trackIdx)
        val mime = inFormat.getString(MediaFormat.KEY_MIME)
            ?: throw IOException("Missing MIME type in $label")

        var sampleRate = inFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channelCount = inFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

        codec = MediaCodec.createDecoderByType(mime)
        codec.configure(inFormat, null, null, 0)
        codec.start()

        val info = MediaCodec.BufferInfo()
        val chunks = ArrayList<FloatArray>()
        var totalFrames = 0
        var inputDone = false
        var outputDone = false

        while (!outputDone) {
            if (!inputDone) {
                val inIdx = codec.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    val inBuf = codec.getInputBuffer(inIdx)!!
                    val read = extractor.readSampleData(inBuf, 0)
                    if (read < 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime.coerceAtLeast(0L), 0)
                        extractor.advance()
                    }
                }
            }

            val outIdx = codec.dequeueOutputBuffer(info, 10_000)
            when {
                outIdx >= 0 -> {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        val stereo = pcmToStereoFloat(outBuf, channelCount, pcmEncoding)
                        if (stereo.isNotEmpty()) {
                            chunks.add(stereo)
                            totalFrames += stereo.size / 2
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val fmt = codec.outputFormat
                    if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channelCount = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    if (fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                        pcmEncoding = fmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                    }
                }
            }
        }

        val merged = FloatArray(totalFrames * 2)
        var offset = 0
        for (c in chunks) {
            c.copyInto(merged, offset)
            offset += c.size
        }
        return if (sampleRate == INTERNAL_SR || totalFrames == 0) {
            merged
        } else {
            resampleStereoLinear(merged, sampleRate, INTERNAL_SR)
        }
    } finally {
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
    }
}

fun decodeAssetStereo48k(context: Context, assetPath: String): FloatArray {
    var afd: AssetFileDescriptor? = null
    var extractor: MediaExtractor? = null
    try {
        afd = context.assets.openFd(assetPath)
        extractor = MediaExtractor()
        extractor.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
        return decodeFromExtractorStereo48k(extractor, assetPath)
    } finally {
        runCatching { extractor?.release() }
        runCatching { afd?.close() }
    }
}

fun decodeUriStereo48k(context: Context, uri: Uri): FloatArray {
    var pfd: ParcelFileDescriptor? = null
    var extractor: MediaExtractor? = null
    try {
        pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IOException("Cannot open URI: $uri")
        extractor = MediaExtractor()
        extractor.setDataSource(pfd.fileDescriptor)
        return decodeFromExtractorStereo48k(extractor, uri.toString())
    } finally {
        runCatching { extractor?.release() }
        runCatching { pfd?.close() }
    }
}

private fun pcmToStereoFloat(buf: java.nio.ByteBuffer, channels: Int, encoding: Int): FloatArray {
    val ch = channels.coerceAtLeast(1)
    return when (encoding) {
        AudioFormat.ENCODING_PCM_FLOAT -> {
            val fb = buf.asFloatBuffer()
            val samples = fb.remaining()
            val frames = samples / ch
            val out = FloatArray(frames * 2)
            for (f in 0 until frames) {
                val base = f * ch
                val l = fb.get(base)
                val r = if (ch >= 2) fb.get(base + 1) else l
                out[f * 2] = if (l.isFinite()) l else 0f
                out[f * 2 + 1] = if (r.isFinite()) r else 0f
            }
            out
        }
        else -> {
            val sb = buf.asShortBuffer()
            val samples = sb.remaining()
            val frames = samples / ch
            val out = FloatArray(frames * 2)
            for (f in 0 until frames) {
                val base = f * ch
                val l = sb.get(base).toFloat() / 32768.0f
                val r = if (ch >= 2) sb.get(base + 1).toFloat() / 32768.0f else l
                out[f * 2] = l
                out[f * 2 + 1] = r
            }
            out
        }
    }
}

private fun resampleStereoLinear(src: FloatArray, srcSr: Int, dstSr: Int): FloatArray {
    val srcFrames = src.size / 2
    if (srcFrames <= 1 || srcSr <= 0) return src
    val ratio = srcSr.toDouble() / dstSr.toDouble()
    val dstFrames = ((srcFrames - 1) / ratio).toInt().coerceAtLeast(1)
    val out = FloatArray(dstFrames * 2)
    for (i in 0 until dstFrames) {
        val pos = i * ratio
        val i0 = floor(pos).toInt().coerceIn(0, srcFrames - 1)
        val i1 = min(i0 + 1, srcFrames - 1)
        val frac = (pos - i0).toFloat()
        val l0 = src[i0 * 2]
        val r0 = src[i0 * 2 + 1]
        val l1 = src[i1 * 2]
        val r1 = src[i1 * 2 + 1]
        out[i * 2] = l0 + (l1 - l0) * frac
        out[i * 2 + 1] = r0 + (r1 - r0) * frac
    }
    return out
}

class LoopingStereoBed(private val pcmInterleaved: FloatArray) : StereoBedSource {
    private val totalFrames = (pcmInterleaved.size / 2).coerceAtLeast(1)
    private var pos = 0

    override fun nextFrame(out: FloatArray) {
        if (pcmInterleaved.size < 2) {
            out[0] = 0f
            out[1] = 0f
            return
        }
        val base = pos * 2
        out[0] = pcmInterleaved[base]
        out[1] = pcmInterleaved[base + 1]
        pos = (pos + 1) % totalFrames
    }
}

fun openBedSource(context: Context, bedSource: String): StereoBedSource {
    val stereo = if (bedSource.startsWith("content://") || bedSource.startsWith("file://")) {
        decodeUriStereo48k(context, Uri.parse(bedSource))
    } else {
        decodeAssetStereo48k(context, bedSource)
    }
    return LoopingStereoBed(stereo)
}

fun analyzeBedFile(context: Context, bedSource: String): BedAnalysis {
    val bed = openBedSource(context, bedSource)
    return try {
        analyzeBedStream(bed, 45f)
    } finally {
        bed.close()
    }
}
