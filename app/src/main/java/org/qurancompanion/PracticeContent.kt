package org.qurancompanion

import android.content.res.AssetManager
import org.json.JSONArray
import org.json.JSONObject

internal data class VerseRange(val first: Int, val last: Int = first, val surah: Int = 112) {
    init {
        require(surah in 1..114 && first in 1..286 && last in first..286)
    }

    val verses get() = first..last
    // Keys 1 through 4 already belong to Al-Ikhlas in existing installations.
    private fun key(n: Int) = if (surah == 112) n else surah * 1000 + n
    val firstKey get() = key(first)
    val lastKey get() = key(last)

    companion object {
        fun stored(a: Int, b: Int): VerseRange {
            require(a / 1000 == b / 1000)
            return VerseRange(a % 1000, b % 1000, if (a < 1000) 112 else a / 1000)
        }
    }
}

internal class PracticeContent(private val assets: AssetManager) {
    val attribution = "النص العثماني • مشروع تنزيل • tanzil.net"
    private fun read(id: String) = assets.open("mushaf/$id.json").bufferedReader().use { it.readText() }
    private val index = JSONArray(read("index"))
    private val packaged = assets.list("reference").orEmpty().toSet()
    private var cached: Pair<Int, JSONObject>? = null

    fun name(s: Int) = index.getJSONObject(s - 1).getString("name")
    fun count(s: Int) = index.getJSONObject(s - 1).getInt("count")
    private fun chapter(s: Int): JSONObject {
        cached?.let { if (it.first == s) return it.second }
        return JSONObject(read(s.toString())).also { cached = s to it }
    }

    fun opening(s: Int) = chapter(s).getString("opening")
    fun verse(s: Int, n: Int) = chapter(s).getJSONArray("verses").getString(n - 1)

    private var commentary: Pair<Int, JSONArray>? = null

    @Synchronized
    fun tafsir(s: Int, n: Int): String {
        require(s in 1..114 && n in 1..count(s))
        val rows = commentary?.takeIf { it.first == s }?.second ?: run {
            val source = assets.open("tafsir/$s.json").bufferedReader().use { JSONObject(it.readText()) }
            require(source.getInt("surah") == s)
            source.getJSONArray("verses").also {
                require(it.length() == count(s))
                commentary = s to it
            }
        }
        return rows.getString(n - 1)
    }

    fun adjacent(verse: VerseRange, forward: Boolean): VerseRange? {
        val s = verse.surah
        val n = verse.first
        return when {
            forward && n < count(s) -> VerseRange(n + 1, surah = s)
            forward && s < 114 -> VerseRange(1, surah = s + 1)
            forward -> null
            n > 1 -> VerseRange(n - 1, surah = s)
            s > 1 -> VerseRange(count(s - 1), surah = s - 1)
            else -> null
        }
    }

    fun clips(range: VerseRange): List<String> = range.verses.map {
        val file = if (range.surah == 112) "$it.mp3" else "${range.surah}-$it.mp3"
        if (file !in packaged) return emptyList()
        "reference/$file"
    }
}
