package com.carmedia.player.diagnostics

import java.util.Locale

/** Everything the device report needs, captured at export time. */
data class DiagnosticsSnapshot(
    val generatedAt: String,
    val appVersion: String,
    val device: DeviceInfo?,
    val permissions: Map<String, Boolean>,
    val volumeTests: List<VolumeTest>,
    val safTests: List<SafTest>,
    val mountEvents: List<String>,
    val formats: List<FormatSupport>,
    val videoSupport: List<VideoFormatSupport>,
    val playbackTests: List<PlaybackTestItem>,
    val pickerAvailable: Boolean?,
    val keyEvents: List<String>,
    val powerEvents: List<String>,
    val logTail: String,
)

/** Builds the Markdown device report for docs/09-DEVICE-REPORT.md. Pure Kotlin, unit-tested. */
object ReportBuilder {

    fun build(s: DiagnosticsSnapshot): String = buildString {
        appendLine("# Car Media Player — Device report")
        appendLine()
        appendLine("Generated: ${s.generatedAt} · App ${s.appVersion}")
        appendLine()

        appendLine("## Device")
        val d = s.device
        if (d == null) {
            appendLine("_not collected_")
        } else {
            table(
                listOf("Field", "Value"),
                listOf(
                    listOf("Manufacturer / model", "${d.manufacturer} ${d.model} (${d.device})"),
                    listOf("Board / hardware", "${d.board} / ${d.hardware}"),
                    listOf("Android", "${d.androidRelease} (API ${d.sdkInt}), patch ${d.securityPatch}"),
                    listOf("Firmware", d.firmware),
                    listOf("Fingerprint", d.fingerprint),
                    listOf("ABI", d.abis.joinToString()),
                    listOf("RAM", "${d.totalRamMb} MB total, ${d.availRamMb} MB free, lowRam=${d.lowRamDevice}"),
                    listOf("App heap", "${d.heapLimitMb} MB (large ${d.largeHeapLimitMb} MB)"),
                    listOf("Display", "${d.displayPx} px, ${d.densityDpi} dpi, ${d.displayDp}, ${"%.0f".format(Locale.US, d.refreshRate)} Hz"),
                ),
            )
        }

        appendLine("## Storage permission")
        if (s.permissions.isEmpty()) appendLine("_none required_")
        s.permissions.forEach { (p, ok) -> appendLine("- ${p.substringAfterLast('.')}: ${if (ok) "granted" else "NOT granted"}") }
        appendLine()

        appendLine("## Volumes (File API)")
        if (s.volumeTests.isEmpty()) {
            appendLine("_not tested_")
        } else {
            table(
                listOf("Volume", "Removable", "State", "Path", "List root", "Write root", "App dir write", "Notes"),
                s.volumeTests.map { t ->
                    listOf(
                        t.volume.description.ifEmpty { t.volume.id },
                        yesNo(t.volume.isRemovable),
                        t.volume.state,
                        t.volume.path ?: "—",
                        t.rootListable?.let { "${yesNo(it)} (${t.rootEntries ?: 0})" } ?: "—",
                        t.rootWritable?.let(::yesNo) ?: "—",
                        t.appDirWritable?.let(::yesNo) ?: "—",
                        t.note ?: "",
                    )
                },
            )
        }

        appendLine("## SAF (Storage Access Framework)")
        appendLine("Document picker available: ${s.pickerAvailable?.let(::yesNo) ?: "not tried"}")
        appendLine()
        if (s.safTests.isNotEmpty()) {
            table(
                listOf("Tree URI", "Persisted", "Children", "Create", "Delete", "Error"),
                s.safTests.map {
                    listOf(
                        it.treeUri,
                        yesNo(it.persisted),
                        it.childCount?.toString() ?: "—",
                        it.createOk?.let(::yesNo) ?: "—",
                        it.deleteOk?.let(::yesNo) ?: "—",
                        it.error ?: "",
                    )
                },
            )
        }

        section("Mount events", s.mountEvents)

        appendLine("## Decoders for key formats")
        table(
            listOf("Format", "MIME", "Decoders", "1080p30"),
            s.formats.map { f ->
                listOf(
                    f.label,
                    f.mime,
                    if (f.decoders.isEmpty()) "**none**" else f.decoders.joinToString { it.name + " (" + hwLabel(it) + ")" },
                    f.decoders.mapNotNull { it.supports1080p30 }.let { v -> if (v.isEmpty()) "—" else yesNo(v.any { it }) },
                )
            },
        )

        appendLine("## Video support (declared by the decoders)")
        val max = VideoSupport.max(s.videoSupport)
        appendLine("Maximum: " + (max?.let { "${it.tier.label} ${it.fps} fps, ${if (it.hardware) "HW" else "SW"} (${it.formats.joinToString()})" } ?: "none"))
        appendLine()
        table(
            listOf("Format") + VideoTier.entries.map { it.label } + "10-bit",
            s.videoSupport.map { f ->
                listOf(f.label) +
                    VideoTier.entries.map { t -> f.tiers[t]?.let { "${it.fps} fps ${if (it.hardware) "HW" else "SW"}" } ?: "no" } +
                    yesNo(f.tenBit)
            },
        )

        appendLine("## Playback tests (ExoPlayer)")
        if (s.playbackTests.isEmpty()) {
            appendLine("_not run_")
            appendLine()
        } else {
            table(
                listOf("File", "Result", "Detail"),
                s.playbackTests.map { listOf(it.name, it.status.name, it.detail) },
            )
        }

        section("Key events", s.keyEvents)
        section("Power & lifecycle events", s.powerEvents)

        appendLine("## Log tail")
        appendLine("```")
        appendLine(s.logTail.replace("```", "'''"))
        appendLine("```")
    }

    private fun hwLabel(d: DecoderInfo): String = when (d.hardware) {
        true -> "HW"
        false -> "SW"
        null -> if (d.hardwareGuess) "HW?" else "SW?"
    }

    private fun yesNo(b: Boolean) = if (b) "yes" else "no"

    private fun StringBuilder.section(title: String, lines: List<String>) {
        appendLine("## $title")
        if (lines.isEmpty()) appendLine("_none_") else lines.forEach { appendLine("- ${it.trim()}") }
        appendLine()
    }

    internal fun cell(text: String): String =
        text.replace("|", "\\|").replace("\r", " ").replace("\n", " ").ifEmpty { " " }

    private fun StringBuilder.table(header: List<String>, rows: List<List<String>>) {
        appendLine(header.joinToString(" | ", "| ", " |") { cell(it) })
        appendLine(header.joinToString(" | ", "| ", " |") { "---" })
        rows.forEach { r -> appendLine(r.joinToString(" | ", "| ", " |") { cell(it) }) }
        appendLine()
    }
}
