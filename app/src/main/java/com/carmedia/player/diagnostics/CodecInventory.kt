package com.carmedia.player.diagnostics

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build

data class DecoderInfo(
    val name: String,
    val types: List<String>,
    /** null = unknown before API 29; then [hardwareGuess] is a name heuristic. */
    val hardware: Boolean?,
    val hardwareGuess: Boolean,
    val maxSize: String?,
    val supports1080p30: Boolean?,
)

data class FormatSupport(val label: String, val mime: String, val decoders: List<DecoderInfo>)

/** P00-08: which decoders the head unit exposes for the formats in the spec. */
object CodecInventory {

    val KEY_FORMATS = listOf(
        "MP3" to "audio/mpeg",
        "AAC (M4A/MP4)" to "audio/mp4a-latm",
        "FLAC" to "audio/flac",
        "Vorbis (OGG)" to "audio/vorbis",
        "Opus" to "audio/opus",
        "PCM (WAV)" to "audio/raw",
        "AC3" to "audio/ac3",
        "E-AC3" to "audio/eac3",
        "DTS" to "audio/vnd.dts",
        "H.264 / AVC" to "video/avc",
        "H.265 / HEVC" to "video/hevc",
        "VP8" to "video/x-vnd.on2.vp8",
        "VP9" to "video/x-vnd.on2.vp9",
        "AV1" to "video/av01",
        "MPEG-4 Part 2" to "video/mp4v-es",
        "H.263" to "video/3gpp",
        "MPEG-2" to "video/mpeg2",
    )

    fun allDecoders(): List<DecoderInfo> =
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            .filter { !it.isEncoder }
            .map { it.toDecoderInfo() }

    fun keyFormats(all: List<DecoderInfo> = allDecoders()): List<FormatSupport> =
        KEY_FORMATS.map { (label, mime) ->
            FormatSupport(label, mime, all.filter { d -> d.types.any { it.equals(mime, ignoreCase = true) } })
        }

    fun isHardware(info: MediaCodecInfo): Boolean =
        if (Build.VERSION.SDK_INT >= 29) info.isHardwareAccelerated else looksLikeHardware(info.name)

    private fun looksLikeHardware(name: String): Boolean {
        val lower = name.lowercase()
        return !(lower.startsWith("omx.google.") || lower.startsWith("c2.android.") || lower.contains(".sw.") || lower.contains("ffmpeg"))
    }

    private fun MediaCodecInfo.toDecoderInfo(): DecoderInfo {
        val hw = if (Build.VERSION.SDK_INT >= 29) isHardwareAccelerated else null
        val guess = looksLikeHardware(name)
        val videoType = supportedTypes.firstOrNull { it.startsWith("video/") }
        var maxSize: String? = null
        var fullHd: Boolean? = null
        if (videoType != null) {
            runCatching {
                val caps = getCapabilitiesForType(videoType).videoCapabilities
                maxSize = "${caps.supportedWidths.upper}×${caps.supportedHeights.upper}"
                fullHd = caps.areSizeAndRateSupported(1920, 1080, 30.0)
            }
        }
        return DecoderInfo(name, supportedTypes.toList(), hw, guess, maxSize, fullHd)
    }
}
