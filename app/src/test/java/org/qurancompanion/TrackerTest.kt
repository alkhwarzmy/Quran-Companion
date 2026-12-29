package org.qurancompanion

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class TrackerTest {
    private val entries by lazy {
        File("build/generated/mushaf/mushaf/search.txt").readLines().map {
            val (s, n, text) = it.split(" ")
            Entry(VerseRange(n.toInt(), surah = s.toInt()), text)
        }
    }
    private val index by lazy { VerseIndex(entries) }
    private fun tracker() = Tracker(index) { verse ->
        val text = entries.first { it.verse == verse }.phones
        listOf(Phones(text, text.indices.map { it / 4 }))
    }

    @Test fun walksAllFourVersesWithoutManualSelection() {
        val tracker = tracker()
        var heard = ""
        for (entry in entries.filter { it.verse.surah == 112 }) {
            for (chunk in entry.phones.chunked(4)) {
                heard += chunk
                tracker.update(heard)
            }
            val result = tracker.update(heard)
            assertEquals(entry.verse, result.verse)
            assertTrue(result.words.isEmpty())
        }
    }

    @Test fun repeatedVerseNeedsDisambiguatingContext() {
        val i = entries.indexOfFirst { it.verse == VerseRange(13, surah = 55) }
        assertNull(index.locate(entries[i].phones))
        val following = entries[i+1]
        assertEquals(i + 1, index.locate(entries[i].phones + following.phones)?.index)
        assertNull(index.locate(""))
        assertNull(index.locate("سسسسسسسسسسسسسسسسسسسسسس"))
    }

    @Test fun findsMiddleOfLongVerseEvenWithOneSubstitution() {
        val i = entries.indexOfFirst { it.verse == VerseRange(282, surah = 2) }
        val phrase = entries[i].phones.substring(150, 190)
        assertEquals(Position(i, 190), index.locate(phrase))
        assertEquals(Position(i, 190), index.locate(phrase.replaceRange(18, 19, "س")))
    }

    @Test fun crossesChapterBoundary() {
        val i = entries.indexOfFirst { it.verse.surah == 113 }
        val tracker = tracker()
        val last = entries[i-1].phones
        tracker.update(last)
        assertEquals(entries[i-1].verse, tracker.update(last).verse)
        assertEquals(entries[i].verse, tracker.update(last + entries[i].phones.take(12)).verse)
    }
}
