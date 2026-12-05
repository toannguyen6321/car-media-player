package com.carmedia.player.diagnostics

import com.carmedia.player.core.util.AppLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * In-memory ring buffers of events shown on the Diagnostics screen (P00-09). Also mirrored to
 * [AppLog] so events from earlier runs (e.g. before an ACC power cut) survive in the log file.
 */
object DiagnosticEvents {
    private const val MAX = 200
    private val timeFormat = ThreadLocal.withInitial { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }

    private val _keys = MutableStateFlow<List<String>>(emptyList())
    val keys: StateFlow<List<String>> = _keys.asStateFlow()

    private val _power = MutableStateFlow<List<String>>(emptyList())
    val power: StateFlow<List<String>> = _power.asStateFlow()

    fun key(message: String) = add(_keys, "Key", message)
    fun power(message: String) = add(_power, "Power", message)

    private fun add(flow: MutableStateFlow<List<String>>, tag: String, message: String) {
        AppLog.i(tag, message)
        val line = "${timeFormat.get()!!.format(Date())}  $message"
        flow.update { (listOf(line) + it).take(MAX) }
    }
}
