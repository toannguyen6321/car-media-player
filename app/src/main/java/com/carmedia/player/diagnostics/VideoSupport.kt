package com.carmedia.player.diagnostics

import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaCodecList

enum class VideoTier(val label: String, val width: Int, val height: Int) {
    HD("720p", 1280, 720),
    FULL_HD("1080p", 1920, 1080),
    QHD("2K (1440p)", 2560, 1440),
    UHD_4K("4K (2160p)", 3840, 2160),
    UHD_8K("8K (4320p)", 7680, 4320),
}

/** [fps] = highest of 60/30/24 the decoder declares; [hardware] false = CPU decoding, may stutter. */
data class TierSupport(val fps: Int, val hardware: Boolean)

/** What one decoder declares for one format (free of Android types, so the rules are testable). */
data class DecoderCaps(val hardware: Boolean, val maxFps: Map<VideoTier, Int>, val tenBit: Boolean)

data class VideoFormatSupport(val label: String, val tiers: Map<VideoTier, TierSupport>, val tenBit: Boolean)

/** The largest video the device declares, and the formats that reach it. */
data class VideoMax(val tier: VideoTier, val fps: Int, val hardware: Boolean, val formats: List<String>)

/**
 * Which video sizes the device can play (2026-12-19 user request). These are the limits the
 * decoders declare to Android, not a measurement: a real file can be tested in "Playback test".
 */
object VideoSupport {

    private val FRAME_RATES = listOf(60, 30, 24)

    private val FORMATS = listOf(
        "H.264 / AVC" to "video/avc",
        "H.265 / HEVC" to "video/hevc",
        "VP9" to "video/x-vnd.on2.vp9",
        "AV1" to "video/av01",
    )

    /** Queries every decoder; call off the main thread. */
    fun collect(): List<VideoFormatSupport> {
        val decoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder }
        return FORMATS.map { (label, mime) ->
            val caps = decoders.mapNotNull { info ->
                val type = info.supportedTypes.firstOrNull { it.equals(mime, ignoreCase = true) } ?: return@mapNotNull null
                runCatching {
                    val c = info.getCapabilitiesForType(type)
                    val video = c.videoCapabilities
                    DecoderCaps(
                        hardware = CodecInventory.isHardware(info),
                        maxFps = VideoTier.entries.mapNotNull { t ->
                            FRAME_RATES.firstOrNull { video.areSizeAndRateSupported(t.width, t.height, it.toDouble()) }?.let { t to it }
                        }.toMap(),
                        tenBit = c.profileLevels.any { it.profile in tenBitProfiles(mime) },
                    )
                }.getOrNull()
            }
            combine(label, caps)
        }
    }

    /** A hardware decoder wins over a software one, whatever frame rate the latter claims. */
    fun combine(label: String, decoders: List<DecoderCaps>): VideoFormatSupport = VideoFormatSupport(
        label = label,
        tiers = VideoTier.entries.mapNotNull { t ->
            decoders.mapNotNull { d -> d.maxFps[t]?.let { TierSupport(it, d.hardware) } }
                .maxWithOrNull(compareBy({ it.hardware }, { it.fps }))
                ?.let { t to it }
        }.toMap(),
        // A software decoder's 10-bit support says nothing useful when hardware plays the format.
        tenBit = decoders.filter { d -> d.hardware || decoders.none { it.hardware } }.any { it.tenBit },
    )

    /** Hardware-decoded maximum; software only when there is no hardware video decoder at all. */
    fun max(formats: List<VideoFormatSupport>): VideoMax? {
        val all = formats.flatMap { f -> f.tiers.map { (tier, s) -> Triple(f.label, tier, s) } }
        val usable = all.filter { it.third.hardware }.ifEmpty { all }
        val best = usable.maxWithOrNull(compareBy({ it.second }, { it.third.fps })) ?: return null
        return VideoMax(
            tier = best.second,
            fps = best.third.fps,
            hardware = best.third.hardware,
            formats = usable.filter { it.second == best.second && it.third.fps == best.third.fps }.map { it.first },
        )
    }

    private fun tenBitProfiles(mime: String): Set<Int> = when (mime) {
        "video/avc" -> setOf(CodecProfileLevel.AVCProfileHigh10)
        "video/hevc" -> setOf(
            CodecProfileLevel.HEVCProfileMain10,
            CodecProfileLevel.HEVCProfileMain10HDR10,
            CodecProfileLevel.HEVCProfileMain10HDR10Plus,
        )
        "video/x-vnd.on2.vp9" -> setOf(
            CodecProfileLevel.VP9Profile2,
            CodecProfileLevel.VP9Profile2HDR,
            CodecProfileLevel.VP9Profile2HDR10Plus,
        )
        "video/av01" -> setOf(
            CodecProfileLevel.AV1ProfileMain10,
            CodecProfileLevel.AV1ProfileMain10HDR10,
            CodecProfileLevel.AV1ProfileMain10HDR10Plus,
        )
        else -> emptySet()
    }
}
