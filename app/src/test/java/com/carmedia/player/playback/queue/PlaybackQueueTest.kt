package com.carmedia.player.playback.queue

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** P01-03/04: queue snapshot, shuffle/repeat combinations, previous/next (T06–T08). */
class PlaybackQueueTest {

    private fun queue(vararg media: Long, start: Int = 0, seed: Int = 42) =
        PlaybackQueue(Random(seed)).apply { replace(media.toList(), start) }

    private fun PlaybackQueue.mediaOfCurrent() = current?.mediaId

    @Test
    fun snapshotStartsAtChosenItemAndKeepsOrder() {
        val q = queue(10, 20, 30, 40, start = 2)
        assertEquals(30L, q.mediaOfCurrent())
        assertEquals(listOf(10L, 20L, 30L, 40L), q.entries.map { it.mediaId })
    }

    @Test
    fun duplicateMediaAreSeparateEntries() {
        val q = queue(7, 7, 7)
        assertEquals(3, q.entries.map { it.entryId }.toSet().size)
        q.skipToNext()
        assertEquals(q.entries[1].entryId, q.currentEntryId)
    }

    @Test
    fun selectInsideQueueDoesNotRebuild() {
        val q = queue(1, 2, 3)
        val before = q.entries.toList()
        val rev = q.revision
        q.select(q.entries[2].entryId)
        assertEquals(before, q.entries)
        assertEquals(rev, q.revision)
        assertEquals(3L, q.mediaOfCurrent())
    }

    @Test
    fun repeatOffStopsAtEnd() {
        val q = queue(1, 2)
        assertEquals(2L, q.skipToNext()?.mediaId)
        assertNull(q.skipToNext())
        assertNull(q.onCompletion())
        assertEquals(2L, q.mediaOfCurrent())
    }

    @Test
    fun repeatAllWraps() {
        val q = queue(1, 2).apply { repeatMode = RepeatMode.ALL }
        q.skipToNext()
        assertEquals(1L, q.onCompletion()?.mediaId)
        assertEquals(2L, q.skipToPrevious()?.mediaId)
    }

    @Test
    fun repeatOneOnlyOnNaturalCompletion() {
        val q = queue(1, 2, 3).apply { repeatMode = RepeatMode.ONE }
        assertEquals(1L, q.onCompletion()?.mediaId)
        assertEquals(1L, q.onCompletion()?.mediaId)
        // Manual Next still advances (T08).
        assertEquals(2L, q.skipToNext()?.mediaId)
        assertEquals(1L, q.skipToPrevious()?.mediaId)
    }

    @Test
    fun repeatOneAtLastItemManualNextEnds() {
        val q = queue(1, 2, start = 1).apply { repeatMode = RepeatMode.ONE }
        assertNull(q.skipToNext())
        assertEquals(2L, q.onCompletion()?.mediaId)
    }

    @Test
    fun previousAtStartWithoutRepeatIsNull() {
        val q = queue(1, 2)
        assertFalse(q.hasPrevious())
        assertNull(q.skipToPrevious())
    }

    @Test
    fun shuffleKeepsCurrentFirstAndVisitsAllOnce() {
        val q = queue(*LongArray(20) { it.toLong() }, start = 5)
        val current = q.currentEntryId
        q.setShuffle(true)
        val order = q.playOrder()
        assertEquals(current, order.first())
        assertEquals(q.entries.map { it.entryId }.toSet(), order.toSet())
        assertEquals(20, order.size)

        val visited = mutableListOf(q.currentEntryId!!)
        while (true) visited += q.skipToNext()?.entryId ?: break
        assertEquals(order, visited) // no early repeat (T08)
        assertNotEquals(q.entries.map { it.entryId }, order) // seed 42 actually shuffles
    }

    @Test
    fun shuffleRepeatAllReusesPermutation() {
        val q = queue(1, 2, 3, 4, 5).apply { repeatMode = RepeatMode.ALL; setShuffle(true) }
        val order = q.playOrder().toList()
        val run1 = (1..5).map { q.onCompletion()!!.entryId }
        val run2 = (1..5).map { q.onCompletion()!!.entryId }
        assertEquals(run1, run2)
        assertEquals(order.drop(1) + order.first(), run1)
    }

    @Test
    fun previousFollowsPlayOrderWhileShuffled() {
        val q = queue(1, 2, 3, 4, 5).apply { setShuffle(true) }
        val order = q.playOrder().toList()
        q.skipToNext()
        q.skipToNext()
        assertEquals(order[1], q.skipToPrevious()?.entryId)
        assertEquals(order[0], q.skipToPrevious()?.entryId)
    }

    @Test
    fun turningShuffleOffKeepsCurrent() {
        val q = queue(1, 2, 3, 4).apply { setShuffle(true) }
        q.skipToNext()
        val cur = q.currentEntryId
        q.setShuffle(false)
        assertEquals(cur, q.currentEntryId)
        assertTrue(q.shuffleOrder().isEmpty())
    }

    @Test
    fun newSnapshotWhileShuffledStartsAtChosenItem() {
        val q = PlaybackQueue(Random(1)).apply { setShuffle(true) }
        q.replace(listOf(10, 20, 30, 40), 3)
        assertEquals(40L, q.mediaOfCurrent())
        assertEquals(q.currentEntryId, q.playOrder().first())
    }

    @Test
    fun playNextInsertsAfterCurrentInBothOrders() {
        val q = queue(1, 2, 3).apply { setShuffle(true) }
        val added = q.playNext(listOf(99))
        assertEquals(99L, q.peekNext()?.mediaId)
        val natural = q.entries.map { it.entryId }
        assertEquals(natural.indexOf(q.currentEntryId!!) + 1, natural.indexOf(added.single().entryId))
    }

    @Test
    fun addToEndAppends() {
        val q = queue(1, 2)
        q.addToEnd(listOf(3, 3))
        assertEquals(listOf(1L, 2L, 3L, 3L), q.entries.map { it.mediaId })
    }

    @Test
    fun removingCurrentMovesToFollowingEntry() {
        val q = queue(1, 2, 3, start = 1)
        assertTrue(q.remove(q.currentEntryId!!))
        assertEquals(3L, q.mediaOfCurrent())
        assertFalse(q.remove(q.entries.first().entryId))
        assertEquals(3L, q.mediaOfCurrent())
    }

    @Test
    fun removingLastCurrentWithoutRepeatEnds() {
        val q = queue(1, 2, start = 1)
        q.remove(q.currentEntryId!!)
        assertNull(q.current)
    }

    @Test
    fun moveChangesNaturalOrderOnly() {
        val q = queue(1, 2, 3).apply { setShuffle(true) }
        val order = q.playOrder().toList()
        q.move(0, 2)
        assertEquals(listOf(2L, 3L, 1L), q.entries.map { it.mediaId })
        assertEquals(order, q.playOrder())
    }

    @Test
    fun restoreValidatesPermutationAndCurrent() {
        val entries = listOf(QueueEntry(5, 50), QueueEntry(6, 60), QueueEntry(9, 90))
        val q = PlaybackQueue(Random(3))
        q.restore(entries, listOf(9, 5, 6), currentEntryId = 5, shuffleEnabled = true, repeatMode = RepeatMode.ALL)
        assertEquals(listOf(9L, 5L, 6L), q.playOrder())
        assertEquals(6L, q.skipToNext()?.entryId)
        assertEquals(9L, q.skipToNext()?.entryId) // repeat-all wraps

        // Corrupt permutation + unknown current: regenerate / fall back instead of trusting it.
        q.restore(entries, listOf(9, 9, 1), currentEntryId = 77, shuffleEnabled = true, repeatMode = RepeatMode.OFF)
        assertEquals(5L, q.currentEntryId)
        assertEquals(setOf(5L, 6L, 9L), q.playOrder().toSet())
        // New entries never reuse restored IDs.
        assertTrue(q.addToEnd(listOf(1)).single().entryId > 9)
    }

    @Test
    fun emptySnapshot() {
        val q = PlaybackQueue()
        assertNull(q.replace(emptyList(), 0))
        assertNull(q.skipToNext())
        assertTrue(q.isEmpty)
    }

    @Test
    fun nextMatchingSkipsUnavailableAndRespectsRepeat() {
        val q = queue(1, 2, 3, 4, start = 1) // current = media 2
        assertEquals(4L, q.nextMatching { it.mediaId == 4L || it.mediaId == 1L }?.mediaId)
        assertNull(q.nextMatching { it.mediaId == 1L }) // no wrap without repeat-all
        q.repeatMode = RepeatMode.ALL
        assertEquals(1L, q.nextMatching { it.mediaId == 1L }?.mediaId)
        assertNull(q.nextMatching { it.mediaId == 2L }) // never the current entry
    }
}
