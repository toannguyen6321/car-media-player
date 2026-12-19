package com.carmedia.player.diagnostics

import com.carmedia.player.data.storage.VolumeInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportBuilderTest {

    private fun snapshot() = DiagnosticsSnapshot(
        generatedAt = "2026-12-05 10:00:00 +0700",
        appVersion = "0.0.1-phase00 (1)",
        device = null,
        permissions = mapOf("android.permission.READ_EXTERNAL_STORAGE" to true),
        volumeTests = listOf(
            VolumeTest(
                volume = VolumeInfo("ABCD-1234", "USB | drive", isPrimary = false, isRemovable = true, state = "mounted", path = "/storage/ABCD-1234", uuid = "ABCD-1234"),
                rootListable = true,
                rootEntries = 12,
                rootWritable = false,
                appDir = null,
                appDirWritable = null,
                note = "EACCES",
            ),
        ),
        safTests = emptyList(),
        mountEvents = emptyList(),
        formats = listOf(FormatSupport("HEVC", "video/hevc", emptyList())),
        videoSupport = listOf(VideoFormatSupport("H.265 / HEVC", mapOf(VideoTier.UHD_4K to TierSupport(30, true)), tenBit = true)),
        playbackTests = listOf(PlaybackTestItem("file:///a.flac", "a.flac", TestStatus.PASS, "audio/flac 44100Hz 2ch")),
        pickerAvailable = false,
        keyEvents = listOf("10:00:00.000  Activity KEYCODE_MEDIA_NEXT (87)"),
        powerEvents = emptyList(),
        logTail = "line with ``` fence",
    )

    @Test fun containsAllSections() {
        val md = ReportBuilder.build(snapshot())
        listOf(
            "## Device", "## Storage permission", "## Volumes (File API)", "## SAF", "## Mount events",
            "## Decoders for key formats", "## Playback tests", "## Key events", "## Power & lifecycle events", "## Log tail",
        ).forEach { assertTrue("missing $it", md.contains(it)) }
    }

    @Test fun reportsFindings() {
        val md = ReportBuilder.build(snapshot())
        assertTrue(md.contains("READ_EXTERNAL_STORAGE: granted"))
        assertTrue(md.contains("Document picker available: no"))
        assertTrue("missing decoder must stand out", md.contains("| HEVC | video/hevc | **none** |"))
        assertTrue(md.contains("Maximum: 4K (2160p) 30 fps, HW (H.265 / HEVC)"))
        assertTrue(md.contains("| a.flac | PASS | audio/flac 44100Hz 2ch |"))
        assertTrue(md.contains("KEYCODE_MEDIA_NEXT"))
    }

    @Test fun escapesTableCellsAndCodeFences() {
        val md = ReportBuilder.build(snapshot())
        assertTrue(md.contains("USB \\| drive"))
        assertTrue(md.contains("line with ''' fence"))
        assertEquals("a \\| b c", ReportBuilder.cell("a | b\nc"))
    }
}
