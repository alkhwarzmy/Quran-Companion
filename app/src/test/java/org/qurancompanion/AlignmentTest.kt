package org.qurancompanion

import org.junit.Assert.assertEquals
import org.junit.Test

class AlignmentTest {
    private val text = "قُلهُوَللَااهُءَحَدڇ"
    private val alignment = Alignment(listOf(Phones(text,
        listOf(0,0,0,1,1,1,1,2,2,2,2,2,2,3,3,3,3,3,3))))

    @Test fun correctPrefixesAndSilenceAreNotErrors() {
        for (n in 0..text.length) {
            repeat(2) { assertEquals(emptySet<Int>(), alignment.update(text.take(n)).words) }
        }
    }

    @Test fun omittedFirstWordAndRevision() {
        val heard = text.drop(3).take(11)
        assertEquals(emptySet<Int>(), alignment.update(heard).words)
        assertEquals(setOf(0), alignment.update(heard).words)
        assertEquals(emptySet<Int>(), alignment.update(text).words)
    }

    @Test fun localizesVowelAndConsonantChanges() {
        for (word in listOf("قَل", "قُسل", "كُل")) {
            val heard = word + text.drop(3)
            assertEquals(setOf(0), alignment.update(heard, true).words)
        }
        assertEquals(setOf(1), alignment.update(text.removeRange(3, 5), true).words)
    }

    @Test fun rejectsUnrelatedOrAmbiguousSpeech() {
        assertEquals(emptySet<Int>(), alignment.update("سسسسسسسسس", true).words)
        val repeated = Alignment(listOf(Phones("aabcd", listOf(0,0,1,1,1))))
        assertEquals(emptySet<Int>(), repeated.update("abcd", true).words)
    }
}
