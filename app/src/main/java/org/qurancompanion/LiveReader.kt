package org.qurancompanion

import android.annotation.SuppressLint
import android.content.res.AssetManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineZipformer2CtcModelConfig
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray

internal class LiveReader(private val assets: AssetManager, private val wave: PracticeWave? = null) {
    @Volatile var stopping = false

    private var chapter: Pair<Int, JSONArray>? = null

    private fun references(range: VerseRange): List<Phones> {
        val rows = chapter?.takeIf { it.first == range.surah }?.second ?: run {
            val data = assets.open("phones/${range.surah}.json").bufferedReader().use { it.readText() }
            JSONArray(data).also { chapter = range.surah to it }
        }
        val variants = rows.getJSONArray(range.first - 1).getJSONArray(1)
        return List(variants.length()) { index ->
            val variant = variants.getJSONArray(index)
            val owners = variant.getJSONArray(1)
            Phones(variant.getString(0), List(owners.length()) { owners.getInt(it) })
        }
    }

    suspend fun run(range: VerseRange, automatic: Boolean, display: suspend (Feedback) -> Unit): Feedback {
        val update: (String, Boolean) -> Feedback = if (automatic || range.first != range.last) {
            val entries = assets.open("mushaf/search.txt").bufferedReader().useLines { lines ->
                lines.map {
                    val (s, a, phones) = it.split(' ', limit = 3)
                    Entry(VerseRange(a.toInt(), surah = s.toInt()), phones)
                }.filter { automatic || (it.verse.surah == range.surah && it.verse.first in range.verses) }.toList()
            }
            Tracker(VerseIndex(entries), ::references).apply { if (!automatic) startAtFirst() }::update
        } else {
            require(range.first == range.last)
            Alignment(references(range))::update
        }
        val config = OnlineRecognizerConfig().apply {
            enableEndpoint = false
            modelConfig = OnlineModelConfig().apply {
                zipformer2Ctc = OnlineZipformer2CtcModelConfig("zipformer/zipformer_p_arabic_v3.1.int8.onnx")
                tokens = "zipformer/tokens.txt"
                numThreads = 2
            }
        }
        val decoder = OnlineRecognizer(assets, config)
        try {
            currentCoroutineContext().ensureActive()
            if (stopping) return Feedback()
            return listen(decoder, update, display)
        } finally {
            decoder.release()
        }
    }

    @SuppressLint("MissingPermission") // Activity requests RECORD_AUDIO before starting this job.
    private suspend fun listen(decoder: OnlineRecognizer, update: (String, Boolean) -> Feedback,
                               display: suspend (Feedback) -> Unit): Feedback {
        val rate = PracticeWave.RATE
        val channel = AudioFormat.CHANNEL_IN_MONO
        val format = AudioFormat.ENCODING_PCM_16BIT
        val minimum = AudioRecord.getMinBufferSize(rate, channel, format)
        check(minimum > 0)
        val mic = AudioRecord(MediaRecorder.AudioSource.MIC, rate, channel, format, maxOf(minimum, rate * 2))
        try {
            check(mic.state == AudioRecord.STATE_INITIALIZED)
            val stream = decoder.createStream("")
            try {
                fun decode(): String {
                    while (decoder.isReady(stream)) decoder.decode(stream)
                    return decoder.getResult(stream).text.replace(" ", "")
                }
                val chunk = ShortArray(4000)
                mic.startRecording()
                check(mic.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                display(Feedback(message = "أستمع الآن… ابدأ القراءة"))
                var samples = 0
                while (!stopping && samples < rate * PracticeWave.LIMIT_SECONDS) {
                    currentCoroutineContext().ensureActive()
                    val size = mic.read(chunk, 0, minOf(chunk.size, rate * PracticeWave.LIMIT_SECONDS - samples))
                    check(size > 0)
                    wave?.append(chunk, size)
                    samples += size
                    stream.acceptWaveform(FloatArray(size) { chunk[it] / 32768f }, rate)
                    display(update(decode(), false))
                }
                mic.stop()
                stream.acceptWaveform(FloatArray(rate / 2), rate)
                stream.inputFinished()
                return update(decode(), true)
            } finally {
                stream.release()
            }
        } finally {
            mic.release()
        }
    }
}
