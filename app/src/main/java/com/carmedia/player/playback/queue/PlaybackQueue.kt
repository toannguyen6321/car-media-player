package com.carmedia.player.playback.queue

import kotlin.random.Random

/** One queue entry. [entryId] is the queue identity: the same media may appear several times (PQ). */
data class QueueEntry(val entryId: Long, val mediaId: Long)

/** Same numeric values as Media3 Player.REPEAT_MODE_* (stored in playback_state.repeat_mode). */
enum class RepeatMode(val media3: Int) {
    OFF(0), ONE(1), ALL(2);

    companion object {
        fun fromMedia3(value: Int) = entries.firstOrNull { it.media3 == value } ?: OFF
    }
}

/**
 * Pure queue model (P01-03/04), no Android dependency. Main-thread only (not synchronized).
 *
 * Rules (docs/01 "Playback và Queue", T06–T09):
 * - A snapshot replaces the queue and starts at the chosen item; selecting inside the queue never
 *   rebuilds it. Duplicate media IDs are separate entries.
 * - Shuffle stores a permutation of entry IDs + the current entry (= cursor). The current entry is
 *   placed first when shuffle is turned on. Repeat-all wraps around and reuses the permutation.
 * - Repeat-one only applies to natural completion ([onCompletion]); [skipToNext] always advances.
 * - Previous follows play order (the permutation while shuffled).
 */
class PlaybackQueue(private val random: Random = Random.Default) {

    private val list = ArrayList<QueueEntry>()
    private val byId = HashMap<Long, QueueEntry>()
    private var shuffleOrder = ArrayList<Long>()
    private var nextEntryId = 1L

    /** Entries in natural (displayed) order. */
    val entries: List<QueueEntry> get() = list

    var shuffleEnabled: Boolean = false
        private set

    var repeatMode: RepeatMode = RepeatMode.OFF

    var currentEntryId: Long? = null
        private set

    /** Bumped on every structural change (entries, order, permutation) — drives persistence. */
    var revision: Long = 0
        private set

    val size: Int get() = list.size
    val isEmpty: Boolean get() = list.isEmpty()
    val current: QueueEntry? get() = currentEntryId?.let(byId::get)

    /** Entry IDs in the order they will be played. */
    fun playOrder(): List<Long> = if (shuffleEnabled) shuffleOrder else list.map { it.entryId }

    /** Permutation of entry IDs, or empty while shuffle is off. */
    fun shuffleOrder(): List<Long> = if (shuffleEnabled) shuffleOrder.toList() else emptyList()

    fun entry(entryId: Long): QueueEntry? = byId[entryId]

    // ---- whole-queue operations ----

    /** New snapshot (ML-13, T07). Returns the entry to play, or null if [mediaIds] is empty. */
    fun replace(mediaIds: List<Long>, startIndex: Int): QueueEntry? {
        list.clear()
        byId.clear()
        mediaIds.forEach { add(QueueEntry(nextEntryId++, it)) }
        currentEntryId = list.getOrNull(startIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0)))?.entryId
        if (shuffleEnabled) reshuffle()
        revision++
        return current
    }

    /**
     * Restore a persisted queue (AR-01..05). An invalid permutation (not exactly the entry IDs) is
     * regenerated rather than trusted; an unknown current entry falls back to the first one.
     */
    fun restore(
        entries: List<QueueEntry>,
        shuffleOrder: List<Long>,
        currentEntryId: Long?,
        shuffleEnabled: Boolean,
        repeatMode: RepeatMode,
    ) {
        list.clear()
        byId.clear()
        entries.forEach(::add)
        nextEntryId = (entries.maxOfOrNull { it.entryId } ?: 0L) + 1
        this.currentEntryId = currentEntryId?.takeIf { it in byId } ?: list.firstOrNull()?.entryId
        this.repeatMode = repeatMode
        this.shuffleEnabled = shuffleEnabled
        if (shuffleEnabled) {
            val valid = shuffleOrder.size == list.size && shuffleOrder.toSet() == byId.keys
            if (valid) this.shuffleOrder = ArrayList(shuffleOrder) else reshuffle()
        } else {
            this.shuffleOrder = ArrayList()
        }
        revision++
    }

    fun clear() {
        list.clear()
        byId.clear()
        shuffleOrder.clear()
        currentEntryId = null
        revision++
    }

    fun setShuffle(enabled: Boolean) {
        if (enabled == shuffleEnabled) return
        shuffleEnabled = enabled
        if (enabled) reshuffle() else shuffleOrder = ArrayList()
        revision++
    }

    // ---- navigation ----

    /** Select an entry already in the queue (PQ-03): the queue is not rebuilt. */
    fun select(entryId: Long): QueueEntry? {
        val e = byId[entryId] ?: return null
        currentEntryId = e.entryId
        return e
    }

    fun peekNext(): QueueEntry? {
        val order = playOrder()
        if (order.isEmpty()) return null
        val i = cursor(order)
        return when {
            i + 1 < order.size -> byId[order[i + 1]]
            repeatMode == RepeatMode.ALL -> byId[order[0]]
            else -> null
        }
    }

    fun peekPrevious(): QueueEntry? {
        val order = playOrder()
        if (order.isEmpty()) return null
        val i = cursor(order)
        return when {
            i - 1 >= 0 -> byId[order[i - 1]]
            repeatMode == RepeatMode.ALL -> byId[order.last()]
            else -> null
        }
    }

    fun hasNext(): Boolean = peekNext() != null
    fun hasPrevious(): Boolean = peekPrevious() != null

    /** Manual Next (also used to skip a failed item): ignores repeat-one. Null = end of queue. */
    fun skipToNext(): QueueEntry? = peekNext()?.also { currentEntryId = it.entryId }

    fun skipToPrevious(): QueueEntry? = peekPrevious()?.also { currentEntryId = it.entryId }

    /** Natural completion of the current item: repeat-one replays it, otherwise like Next. */
    fun onCompletion(): QueueEntry? =
        if (repeatMode == RepeatMode.ONE) current else skipToNext()

    /**
     * The first entry after the current one in play order that satisfies [accept] (wrapping only
     * with repeat-all); the current entry itself is never returned. Used when a source disappears.
     */
    fun nextMatching(accept: (QueueEntry) -> Boolean): QueueEntry? {
        val order = playOrder()
        if (order.isEmpty()) return null
        val i = cursor(order)
        val candidates = if (repeatMode == RepeatMode.ALL) {
            (1 until order.size).map { order[(i + it).mod(order.size)] }
        } else {
            order.drop(i + 1)
        }
        return candidates.firstNotNullOfOrNull { id -> byId[id]?.takeIf(accept) }
    }

    /** First entry in play order (where playback restarts after the queue ended). */
    fun first(): QueueEntry? = playOrder().firstOrNull()?.let(byId::get)

    // ---- edits (PQ-04..08) ----

    /** Insert right after the current entry, both in natural and in play order. */
    fun playNext(mediaIds: List<Long>): List<QueueEntry> {
        val added = mediaIds.map { QueueEntry(nextEntryId++, it) }
        if (added.isEmpty()) return added
        val cur = currentEntryId
        val at = if (cur == null) list.size else list.indexOfFirst { it.entryId == cur } + 1
        list.addAll(at, added)
        added.forEach { byId[it.entryId] = it }
        if (shuffleEnabled) {
            val sAt = if (cur == null) shuffleOrder.size else shuffleOrder.indexOf(cur) + 1
            shuffleOrder.addAll(sAt, added.map { it.entryId })
        }
        if (cur == null) currentEntryId = added.first().entryId
        revision++
        return added
    }

    fun addToEnd(mediaIds: List<Long>): List<QueueEntry> {
        val added = mediaIds.map { QueueEntry(nextEntryId++, it) }
        if (added.isEmpty()) return added
        added.forEach(::add)
        if (shuffleEnabled) shuffleOrder.addAll(added.map { it.entryId })
        if (currentEntryId == null) currentEntryId = added.first().entryId
        revision++
        return added
    }

    /**
     * Remove an entry. If it was the current one, the following entry in play order becomes
     * current (or null at the end of the queue); returns true in that case.
     */
    fun remove(entryId: Long): Boolean {
        val e = byId[entryId] ?: return false
        val wasCurrent = entryId == currentEntryId
        val replacement = if (wasCurrent) {
            val order = playOrder()
            val i = order.indexOf(entryId)
            order.getOrNull(i + 1) ?: if (repeatMode == RepeatMode.ALL) order.firstOrNull { it != entryId } else null
        } else {
            null
        }
        list.remove(e)
        byId.remove(entryId)
        shuffleOrder.remove(entryId)
        if (wasCurrent) currentEntryId = replacement
        revision++
        return wasCurrent
    }

    /** Reorder in natural order; the shuffle permutation (by entry ID) is unaffected. */
    fun move(from: Int, to: Int) {
        if (from !in list.indices || to !in list.indices || from == to) return
        list.add(to, list.removeAt(from))
        revision++
    }

    // ---- internals ----

    private fun add(e: QueueEntry) {
        list.add(e)
        byId[e.entryId] = e
    }

    private fun cursor(order: List<Long>): Int {
        val cur = currentEntryId ?: return -1
        return order.indexOf(cur)
    }

    private fun reshuffle() {
        val ids = list.map { it.entryId }.toMutableList()
        val cur = currentEntryId
        if (cur != null) ids.remove(cur)
        ids.shuffle(random)
        shuffleOrder = ArrayList<Long>(list.size).apply {
            if (cur != null) add(cur)
            addAll(ids)
        }
    }
}
