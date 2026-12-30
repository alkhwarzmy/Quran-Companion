package org.qurancompanion

internal data class Phones(val text: String, val owners: List<Int>)
internal enum class Difference(val label: String) {
    Repeated("تكرار كلمة محتمل"), Missing("حذف صوت محتمل"), Extra("زيادة صوت محتملة"), Changed("تغيّر صوت محتمل")
}
internal data class Finding(val word: Int, val kind: Difference, val position: Int)
internal data class Feedback(
    val findings: Set<Finding> = emptySet(),
    val message: String = "",
    val verse: VerseRange? = null,
    val reliable: Boolean = false,
) {
    val words get() = findings.mapTo(mutableSetOf()) { it.word }
}

internal data class ReviewLog(val entries: Map<VerseRange, Set<Finding>> = emptyMap()) {
    fun update(result: Feedback, fallback: VerseRange?): ReviewLog {
        val key = result.verse ?: fallback ?: return this
        if (!result.reliable) return this
        if (result.findings.isEmpty()) return if (key in entries) ReviewLog(entries - key) else this
        return ReviewLog(entries + (key to result.findings))
    }
}

internal class Alignment(private val refs: List<Phones>) {
    private var previous = emptySet<Finding>()
    private data class Match(val cost: Int, val end: Int, val edits: Set<Finding>)

    private fun align(ref: Phones, heard: String, final: Boolean): Match {
        val m = heard.length
        val n = minOf(ref.text.length, 2 * m)
        val cost = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) cost[i][0] = i
        for (j in 0..m) cost[0][j] = j
        for (i in 1..n) for (j in 1..m) {
            val change = if (ref.text[i-1] == heard[j-1]) 0 else 1
            cost[i][j] = minOf(cost[i-1][j]+1, cost[i][j-1]+1, cost[i-1][j-1]+change)
        }
        // No cost for the unread suffix. Each optimal path crosses every edit
        // level once. Only keep edits common to every path at that level.
        val best = (1..n).minOf { cost[it][m] }
        val ends = (1..n).filter { cost[it][m] == best }
        val end = ends.first()
        if (best == 0 || best > end * 0.35) return Match(best, end, emptySet())
        val choices = arrayOfNulls<Finding>(best + 1)
        val uncertain = BooleanArray(best + 1)
        val pending = ArrayDeque<Int>()
        val seen = BooleanArray((n+1)*(m+1))
        fun visit(i: Int, j: Int) {
            val cell = i*(m+1)+j
            if (!seen[cell]) {
                pending.addLast(cell)
                seen[cell] = true
            }
        }
        fun note(level: Int, pos: Int, kind: Difference) {
            val owner = ref.owners.getOrNull(pos) ?: -1
            val edit = Finding(owner, kind, pos)
            if (owner < 0 || (kind == Difference.Extra && ref.owners.getOrNull(pos-1) != owner) ||
                (choices[level] != null && choices[level] != edit)) uncertain[level] = true
            choices[level] = edit
        }
        ends.forEach { visit(it, m) }
        while (pending.isNotEmpty()) {
            val cell = pending.removeLast()
            val i = cell / (m+1)
            val j = cell % (m+1)
            val level = cost[i][j]
            if (level == 0) continue
            if (i > 0 && j > 0) {
                val same = ref.text[i-1] == heard[j-1]
                if (cost[i-1][j-1] + (if (same) 0 else 1) == level) {
                    if (!same) note(level, i-1, Difference.Changed)
                    visit(i-1, j-1)
                }
            }
            if (i > 0 && cost[i-1][j]+1 == level) {
                note(level, i-1, Difference.Missing)
                visit(i-1, j)
            }
            if (j > 0 && cost[i][j-1]+1 == level) {
                note(level, i, Difference.Extra)
                visit(i, j-1)
            }
        }
        val edits = mutableSetOf<Finding>()
        for (level in 1..best) {
            val edit = choices[level] ?: continue
            if (uncertain[level] || ref.owners.lastIndexOf(edit.word) >= end) continue
            if (final || edit.position + 3 <= end) edits.add(edit)
        }
        return Match(best, end, edits)
    }

    // A repeated word has several equally cheap symbol alignments. Only label
    // it when removing a whole second copy restores the exact spoken prefix.
    private fun repetition(ref: Phones, heard: String): Finding? {
        if (ref.text.startsWith(heard)) return null
        var found: Finding? = null
        var start = 0
        while (start < ref.text.length) {
            val owner = ref.owners[start]
            var end = start + 1
            while (end < ref.text.length && ref.owners[end] == owner) end++
            if (end > heard.length || !ref.text.regionMatches(start, heard, start, end - start)) break
            val length = end - start
            val after = end + length
            if (owner >= 0 && length >= 3 && heard.length >= after + 4 &&
                heard.regionMatches(end, ref.text, start, length) &&
                ref.text.regionMatches(end, heard, after, heard.length - after)) {
                if (found != null) return null
                found = Finding(owner, Difference.Repeated, start)
            }
            start = end
        }
        return found
    }

    fun update(heard: String, final: Boolean = false): Feedback {
        val prior = previous
        previous = emptySet()
        if (heard.isEmpty()) return Feedback(message = if (final) "لم ألتقط تلاوة واضحة." else "أستمع الآن…")
        if (refs.any { it.text.length.toLong() * heard.length > 2_000_000 }) {
            return Feedback(message = "المقطع طويل. جرّب قراءة أقصر.")
        }
        val repeated = refs.map { repetition(it, heard) }.distinct().singleOrNull()
        if (repeated != null) {
            previous = setOf(repeated)
            if (final || repeated in prior) {
                return Feedback(previous, "تحقّق من تكرار الكلمة الملوّنة.", reliable = true)
            }
            return Feedback(message = "متابعة القراءة…")
        }
        val matches = refs.map { align(it, heard, final) }
        val min = matches.minOf { it.cost }
        val best = matches.filter { it.cost == min }
        if (best.any { min > it.end * 0.35 }) {
            return Feedback(message = "أحتاج إلى مزيد من القراءة لتحديد الموضع.")
        }
        previous = best.map { it.edits }.reduce { a, b -> a.intersect(b) }
        val marked = if (final) previous else previous.intersect(prior)
        val message = when {
            marked.isNotEmpty() -> "راجع المواضع الملوّنة. قد يخطئ التعرّف الآلي."
            !final -> "متابعة القراءة…"
            refs.any { it.text == heard } -> "تطابقت الرموز الصوتية مع المرجع. لا يشمل ذلك كل أحكام التجويد."
            best.none { match -> refs.any { it.text.length == match.end } } -> "لم تتأكد قراءة الآية كاملة."
            else -> "اختلاف صوتي دون موضع مؤكد."
        }
        return Feedback(marked, message, reliable = min == 0 || marked.isNotEmpty())
    }
}
