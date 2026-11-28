package org.qurancompanion

import android.content.res.AssetManager
import org.json.JSONObject

internal data class VerseRange(val first: Int, val last: Int = first) {
    init {
        require(first in 1..4 && last in first..4)
    }

    val verses get() = first..last
}

internal class PracticeContent(assets: AssetManager) {
    private val source = assets.open("content/al-ikhlas.json").bufferedReader().use {
        JSONObject(it.readText())
    }
    private val ayahs = source.getJSONArray("ayahs")
    val attribution: String = source.getString("attribution")
    val referenceClips: Map<Int, String>

    init {
        require(source.getInt("surah") == 112 && ayahs.length() == 4)
        val packaged = assets.list("reference").orEmpty().toSet()
        referenceClips = (1..4).mapNotNull { number ->
            val ayah = ayahs.getJSONObject(number - 1)
            require(ayah.getInt("number") == number && ayah.getString("text").isNotBlank())
            if (ayah.isNull("audio")) return@mapNotNull null
            val file = ayah.getString("audio")
            require(file == "$number.mp3" && file in packaged)
            number to "reference/$file"
        }.toMap()
    }

    fun verse(number: Int): String = ayahs.getJSONObject(number - 1).getString("text")

    fun clips(range: VerseRange): List<String> =
        range.verses.mapNotNull(referenceClips::get).takeIf { it.size == range.verses.count() }.orEmpty()
}
