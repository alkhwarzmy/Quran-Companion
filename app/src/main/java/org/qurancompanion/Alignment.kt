package org.qurancompanion

internal data class Phones(val text: String, val owners: List<Int>)
internal data class Feedback(val words: Set<Int> = emptySet(), val message: String = "", val verse: VerseRange? = null)

internal class Alignment(private val refs: List<Phones>) {
    private var previous = emptySet<Int>()
    private data class Match(val errors: Int, val prefix: String, val words: Set<Int>?)

    // The best endpoint is free: trailing, unread text incurs no deletions.
    private fun align(ref: Phones, heard: String, final: Boolean): Match {
        val m = heard.length
        val n = minOf(ref.text.length, 2 * m)
        val cost = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) cost[i][0] = i
        for (j in 0..m) cost[0][j] = j
        for (i in 1..n) for (j in 1..m) {
            val change = if (ref.text[i - 1] == heard[j - 1]) 0 else 1
            cost[i][j] = minOf(cost[i - 1][j] + 1, cost[i][j - 1] + 1, cost[i - 1][j - 1] + change)
        }
        val best = (1..n).minOf { cost[it][m] }
        val end = (1..n).singleOrNull { cost[it][m] == best } ?: return Match(best, "", null)
        val prefix = ref.text.take(end)
        val words = mutableSetOf<Int>()
        var i = end
        var j = m
        while (i > 0 || j > 0) {
            val same = i > 0 && j > 0 && ref.text[i - 1] == heard[j - 1]
            val diag = i > 0 && j > 0 && cost[i][j] == cost[i - 1][j - 1] + (if (same) 0 else 1)
            val del = i > 0 && cost[i][j] == cost[i - 1][j] + 1
            val ins = j > 0 && cost[i][j] == cost[i][j - 1] + 1
            if ((diag && (del || ins)) || (del && ins)) return Match(best, prefix, null)
            if (!ins) i--
            if (!del) j--
            if (diag && same) continue
            val owner = ref.owners.getOrNull(i) ?: continue
            if (owner < 0 || (ins && ref.owners.getOrNull(i - 1) != owner)) continue
            if (end < ref.text.length && ref.owners.lastIndexOf(owner) >= end) continue
            if (final || i + 3 <= end) words.add(owner)
        }
        return Match(best, prefix, words)
    }

    fun update(heard: String, final: Boolean = false): Feedback {
        val prior = previous
        previous = emptySet()
        if (heard.isEmpty()) return Feedback(message = if (final) "لم ألتقط تلاوة واضحة." else "أستمع الآن…")
        if (refs.any { it.text.length.toLong() * heard.length > 2_000_000 }) {
            return Feedback(message = "المقطع طويل. جرّب قراءة أقصر.")
        }
        val matches = refs.map { align(it, heard, final) }
        val min = matches.minOf { it.errors }
        val best = matches.filter { it.errors == min }.distinct().singleOrNull()
        if (best?.words == null || min > best.prefix.length * 0.35) {
            return Feedback(message = "تعذّر تحديد الموضع بدقة. تحقّق من الآية ووضوح الصوت.")
        }
        previous = best.words
        val marked = if (final) previous else previous.intersect(prior)
        val message = when {
            marked.isNotEmpty() -> "راجع الكلمات الملوّنة. قد يخطئ التعرّف الآلي."
            !final -> "متابعة القراءة…"
            refs.any { it.text == heard } -> "تطابقت الرموز الصوتية مع المرجع. لا يشمل ذلك كل أحكام التجويد."
            refs.none { it.text == best.prefix } -> "لم تتأكد قراءة الآية كاملة."
            else -> "اختلاف صوتي دون موضع مؤكد."
        }
        return Feedback(marked, message)
    }
}
