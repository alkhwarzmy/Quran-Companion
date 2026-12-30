package org.qurancompanion

internal data class Entry(val verse: VerseRange, val phones: String)
internal data class Position(val index: Int, val offset: Int)

// Search a suffix of the transcript so introductions and a changed reading position
// do not permanently displace alignment. Bound both the window and candidate count.
internal class VerseIndex(val entries: List<Entry>) {
    private val starts = IntArray(entries.size)
    private val corpus = buildString {
        entries.forEachIndexed { i, entry ->
            starts[i] = length
            append(entry.phones)
        }
    }

    private fun position(end: Int): Position {
        val found = starts.binarySearch(end - 1)
        val index = if (found >= 0) found else -found - 2
        return Position(index, end - starts[index])
    }

    fun locate(heard: String): Position? {
        if (heard.length < 12) return null
        val query = heard.takeLast(48)
        val first = corpus.indexOf(query)
        if (first >= 0) {
            if (corpus.indexOf(query, first + 1) >= 0) return null
            return position(first + query.length)
        }
        if (query.length < 16) return null
        // An exact seed proposes an endpoint. Score the surrounding context
        // with edit distance, allowing insertions or omissions between seeds.
        val candidates = mutableSetOf<Int>()
        for (i in 0..query.length - 6 step 5) {
            val seed = query.substring(i, i + 6)
            var at = corpus.indexOf(seed)
            var hits = 0
            while (at >= 0 && hits++ < 80) {
                candidates.add(at + query.length - i)
                at = corpus.indexOf(seed, at + 1)
            }
        }
        var best = Int.MAX_VALUE
        var second = Int.MAX_VALUE
        var endpoint = -1
        val row = IntArray(query.length + 1)
        for (end in candidates) {
            if (end !in 1..corpus.length) continue
            for (j in row.indices) row[j] = j
            for (i in maxOf(0, end - query.length - 6) until end) {
                var diagonal = 0
                for (j in 1..query.length) {
                    val old = row[j]
                    row[j] = minOf(old + 1, row[j-1] + 1, diagonal + if (query[j-1] == corpus[i]) 0 else 1)
                    diagonal = old
                }
            }
            val score = row.last()
            if (score < best) {
                second = best
                best = score
                endpoint = end
            } else second = minOf(second, score)
        }
        return if (best <= query.length / 6 && second - best >= 2) position(endpoint) else null
    }
}

internal class Tracker(
    private val index: VerseIndex,
    private val references: (VerseRange) -> List<Phones>,
) {
    private var current = -1
    private var start = 0
    private var alignment: Alignment? = null
    private var lastText = ""
    private var lastHit: Position? = null
    private var suggestion = -1
    private var offset = 0

    fun startAtFirst() {
        current = 0
        alignment = Alignment(references(index.entries.first().verse))
    }

    fun update(heard: String, final: Boolean = false): Feedback {
        val changed = heard != lastText
        val hit = if (changed) index.locate(heard) else lastHit
        lastText = heard
        lastHit = hit
        if (hit != null && hit.index != current) {
            val follows = current >= 0 && hit.index == current + 1
            if (final || (follows && hit.offset >= 4) || suggestion == hit.index) {
                current = hit.index
                val verse = index.entries[current].verse
                start = maxOf(0, heard.length - hit.offset)
                offset = maxOf(0, hit.offset - heard.length)
                val variants = references(verse).mapNotNull {
                    if (it.text.length <= offset) null
                    else Phones(it.text.drop(offset), it.owners.drop(offset))
                }
                alignment = if (variants.isEmpty()) null else Alignment(variants)
            }
        }
        suggestion = hit?.index ?: -1
        if (current < 0 || heard.length <= start || (hit != null && hit.index != current)) {
            return Feedback(message = if (final) "تعذّر تحديد الآية بثقة." else "أتابع القراءة… واصل حتى يتضح الموضع.")
        }
        val entry = index.entries[current]
        val part = heard.drop(start)
        if (part.length > entry.phones.length - offset + 5 && hit == null) {
            return Feedback(message = "أبحث عن موضع القراءة من جديد…")
        }
        val result = alignment?.update(part, final) ?: return Feedback(message = "أبحث عن الآية…")
        val message = if (offset > 0 && final && result.words.isEmpty())
            "بدأت المتابعة من داخل الآية. لم تُقيّم الآية كاملة." else result.message
        return result.copy(verse = entry.verse, message = message)
    }
}
