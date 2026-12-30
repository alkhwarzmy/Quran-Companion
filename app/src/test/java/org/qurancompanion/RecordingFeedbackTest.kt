package org.qurancompanion

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class RecordingFeedbackTest {
    private val text = "قُلهُوَللَااهُءَحَدڇ"
    private val ref = Phones(text, listOf(0,0,0,1,1,1,1,2,2,2,2,2,2,3,3,3,3,3,3))
    private val verse = VerseRange(1, surah = 112)

    @Test fun distinguishesEditsWhileStillReading() {
        for ((word, kind) in listOf("" to Difference.Missing, "قَل" to Difference.Changed, "قُسل" to Difference.Extra)) {
            val matcher = Alignment(listOf(ref))
            val part = word + text.substring(3, 14)
            assertTrue(matcher.update(part).findings.isEmpty())
            val result = matcher.update(part)
            assertEquals(setOf(0), result.words)
            assertEquals(setOf(kind), result.findings.map { it.kind }.toSet())
        }
    }

    @Test fun repeatsOnlyAfterContextAndConfirmation() {
        val matcher = Alignment(listOf(ref))
        val phrase = text.take(3) + text.take(10)
        assertTrue(matcher.update(phrase).words.isEmpty())
        assertEquals(Difference.Repeated, matcher.update(phrase).findings.single().kind)
        val actual = "abcabcdefg"
        val valid = Alignment(listOf(Phones(actual, actual.indices.map { it / 3 })))
        repeat(3) { assertTrue(valid.update(actual).words.isEmpty()) }
    }

    @Test fun ambiguousLaterEditDoesNotInvalidateEarlierWord() {
        val matcher = Alignment(listOf(Phones("abcdefghhijk", listOf(0,0,0,1,1,1,2,2,2,3,3,3))))
        val result = matcher.update("xbcdefghijk", true)
        assertEquals(setOf(0), result.words)
    }

    @Test fun retainsEarlierVerseButRetractsRevisedPrediction() {
        val matcher = Alignment(listOf(ref))
        val first = matcher.update(text.drop(3), true).copy(verse = verse)
        val next = VerseRange(2, surah = 112)
        val log = ReviewLog().update(first, null).update(first.copy(verse = next), null)
        assertEquals(2, log.entries.size)
        assertEquals(log, log.update(Feedback(verse = verse), null))
        val revised = log.update(matcher.update(text), verse)
        assertEquals(setOf(next), revised.entries.keys)
    }

    @Test fun roundTripWaveUsesOnlyValidSamples() {
        val wave = PracticeWave()
        val file = File.createTempFile("practice", ".wav")
        try {
            assertFalse(wave.write(file))
            val data = ShortArray(4020) { (it - 2000).toShort() }
            wave.append(data, 4000)
            wave.append(shortArrayOf(-32768, 32767), 2)
            assertTrue(wave.write(file))
            val buffer = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(44 + 8004, buffer.capacity())
            assertEquals(buffer.capacity()-8, buffer.getInt(4))
            assertEquals(16000, buffer.getInt(24))
            assertEquals(8004, buffer.getInt(40))
            assertEquals(-2000, buffer.getShort(44).toInt())
            assertEquals(-32768, buffer.getShort(8044).toInt())
            assertEquals(32767, buffer.getShort(8046).toInt())
        } finally {
            file.delete()
        }
    }
}
