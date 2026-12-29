package org.qurancompanion

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal enum class Playback { Idle, Reference, Pending, Saved }

internal data class PracticeState(
    val initialized: Boolean = false,
    val loading: Boolean = true,
    val range: VerseRange = VerseRange(1),
    val attempts: Int = 0,
    val reviews: List<ReviewItem> = emptyList(),
    val today: Long = LocalDate.now().toEpochDay(),
    val hidden: Boolean = false,
    val hint: Boolean = false,
    val repeat: Boolean = false,
    val automatic: Boolean = false,
    val located: VerseRange? = null,
    val live: Boolean = false,
    val marked: Set<Int> = emptySet(),
    val recording: Boolean = false,
    val pending: Boolean = false,
    val saved: Boolean = false,
    val writing: Boolean = false,
    val rated: Boolean = false,
    val playback: Playback = Playback.Idle,
    val message: String = "",
) {
    val memorized get() = reviews.any { it.range == range }
    val due get() = reviews.filter { it.dueDay <= today }
}

internal class PracticeViewModel(application: Application) : AndroidViewModel(application) {
    val content = PracticeContent(application.assets)
    private val audio = PracticeAudio(application)
    private val store = PracticeStore(application, PracticeDatabase.get(application))
    private val storageWrites = Mutex()
    private val mutableState = MutableStateFlow(PracticeState())
    val state = mutableState.asStateFlow()
    private var sessionId = UUID.randomUUID().toString()

    init {
        load()
    }

    fun retryLoad() {
        if (!current.loading && !current.initialized) load()
    }

    private fun load() {
        set(current.copy(loading = true, message = ""))
        viewModelScope.launch {
            write("تعذّر قراءة التقدّم. أعد المحاولة.") {
                val progress = store.initialize()
                combine(store.progressUpdates, store.reviewItems) { latest, reviews ->
                    (latest ?: progress) to reviews
                }.catch {
                    set(current.copy(message = "تعذّر تحديث المراجعات."))
                }.collect { (latest, reviews) ->
                    val range = if (current.initialized) current.range else latest.range
                    set(current.copy(
                        initialized = true, loading = false, range = range, attempts = latest.attemptCount,
                        reviews = reviews, saved = audio.hasAttempt(range),
                    ))
                }
            }
            if (current.loading) set(current.copy(loading = false))
        }
    }

    fun select(range: VerseRange, review: Boolean = false) {
        if (current.recording || current.writing) return
        if (range == current.range && !review) return
        stopPlayback()
        if (!audio.discardPending()) {
            set(current.copy(message = "تعذّر حذف التسجيل المؤقت. أعد المحاولة قبل تغيير المقطع."))
            return
        }
        newSession()
        set(current.copy(
            range = range, live = current.live && range.first == range.last, marked = emptySet(), hidden = review, hint = false, pending = false,
            saved = audio.hasAttempt(range), rated = false, message = "",
        ))
        viewModelScope.launch {
            write("تعذّر حفظ آخر موضع.") { storageWrites.withLock { store.visit(range) } }
        }
    }

    fun toggleHidden() = set(current.copy(hidden = !current.hidden, hint = false))
    fun toggleHint() = set(current.copy(hint = !current.hint))

    fun toggleRepeat() {
        stopPlayback()
        set(current.copy(repeat = !current.repeat))
    }

    fun refreshToday() = set(current.copy(today = LocalDate.now().toEpochDay()))

    fun permissionDenied() = set(current.copy(message = "يلزم إذن الميكروفون للتسجيل. يمكنك متابعة التمرين والتقييم اليدوي."))

    private var reader: LiveReader? = null
    private var listening: Job? = null

    fun toggleAutomatic() {
        if (current.recording || current.writing) return
        stopPlayback()
        set(current.copy(automatic = !current.automatic, live = !current.automatic,
            located = null, marked = emptySet(), message = ""))
    }

    fun toggleLive() {
        if (current.recording || current.range.first != current.range.last) return
        set(current.copy(live = !current.live, marked = emptySet(), message = ""))
    }

    private fun startLive() {
        val range = current.range
        val automatic = current.automatic
        val active = LiveReader(getApplication<Application>().assets)
        reader = active
        set(current.copy(recording = true, located = null, marked = emptySet(), message = "جارٍ تجهيز النموذج…"))
        listening = viewModelScope.launch {
            val feedback = try {
                withContext(Dispatchers.Default) {
                    active.run(range, automatic) { result ->
                        withContext(Dispatchers.Main) {
                            if (reader === active) set(current.copy(located = result.verse, marked = result.words, message = result.message))
                        }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: LinkageError) {
                Feedback(message = "التعرّف الصوتي غير متاح على هذا الجهاز.")
            } catch (_: Exception) {
                Feedback(message = "تعذّرت المتابعة. تحقق من الميكروفون أو استخدم التسجيل العادي.")
            }
            if (reader === active) {
                reader = null
                set(current.copy(recording = false, located = feedback.verse, marked = feedback.words, message = feedback.message))
            }
        }
    }

    fun beginRecording() {
        if (!current.initialized || current.recording || current.writing) return
        stopPlayback()
        if (current.live) return startLive()
        try {
            audio.startRecording {
                set(current.copy(recording = false, message = "تعذّر التسجيل. أعد المحاولة."))
            }
            set(current.copy(recording = true, message = "التسجيل جارٍ"))
        } catch (_: Exception) {
            set(current.copy(message = "تعذّر تشغيل الميكروفون. أعد المحاولة."))
        }
    }

    fun finishRecording() {
        if (!current.recording) return
        reader?.let { it.stopping = true; return }
        val range = current.range
        val completed = audio.finishRecording(range)
        if (completed) newSession()
        set(current.copy(
            recording = false, pending = audio.hasPending(range), rated = current.rated && !completed,
            message = if (completed) "التسجيل مؤقت. يمكنك الاستماع إليه أو الاحتفاظ به." else "تعذّر حفظ التسجيل المؤقت. جرّب مقطعًا أطول.",
        ))
        if (completed) viewModelScope.launch {
            write("تعذّر تحديث عدّاد التسجيلات.") { store.recordPractice() }
        }
    }

    fun cancelRecording(message: String = "أُلغي التسجيل.") {
        if (!current.recording) return
        if (reader != null) {
            reader = null
            listening?.cancel()
            set(current.copy(recording = false, located = null, marked = emptySet(), message = message))
            return
        }
        audio.discardRecording()
        set(current.copy(recording = false, message = message))
    }

    fun keepRecording() {
        stopPlayback()
        val saved = audio.keepPending(current.range)
        set(current.copy(
            pending = audio.hasPending(current.range), saved = audio.hasAttempt(current.range),
            message = if (saved) "حُفظ التسجيل على هذا الجهاز." else "تعذّر الاحتفاظ بالتسجيل.",
        ))
    }

    fun discardPending() {
        stopPlayback()
        val deleted = audio.discardPending()
        set(current.copy(
            pending = audio.hasPending(current.range),
            message = if (deleted) "حُذف التسجيل المؤقت." else "تعذّر حذف التسجيل المؤقت.",
        ))
    }

    fun deleteSaved() {
        stopPlayback()
        val deleted = audio.deleteAttempt(current.range)
        set(current.copy(
            saved = audio.hasAttempt(current.range),
            message = if (deleted) "حُذف التسجيل المحفوظ." else "تعذّر حذف التسجيل.",
        ))
    }

    fun togglePlayback(target: Playback) {
        if (current.recording || target == Playback.Idle) return
        if (current.playback == target) {
            stopPlayback()
            return
        }
        val range = current.range
        set(current.copy(playback = target, message = ""))
        val end = { set(current.copy(playback = Playback.Idle)) }
        val fail = { set(current.copy(playback = Playback.Idle, message = "تعذّر تشغيل المقطع.")) }
        try {
            when (target) {
                Playback.Reference -> audio.playReference(content.clips(range), current.repeat, end, fail)
                Playback.Pending, Playback.Saved -> audio.playAttempt(range, target == Playback.Pending, end, fail)
                Playback.Idle -> Unit
            }
        } catch (_: Exception) {
            fail()
        }
    }

    fun addMemorized() {
        if (current.writing || current.memorized || current.recording) return
        val range = current.range
        commitReview("أُضيف المقطع إلى المحفوظ.", "تعذّر إضافة المقطع.") {
            store.addMemorized(range, LocalDate.now().toEpochDay())
        }
    }

    fun rate(rating: Rating) {
        if (current.writing || current.rated || current.recording) return
        val range = current.range
        val id = sessionId
        commitReview("حُفظ تقييمك وحُدّث موعد المراجعة.", "تعذّر حفظ التقييم.") {
            store.rate(id, range, rating, LocalDate.now().toEpochDay())
            set(current.copy(rated = true))
        }
    }

    fun tryAgain() {
        if (current.recording || current.writing || !current.rated) return
        newSession()
        set(current.copy(rated = false, hint = false, message = ""))
    }

    private fun commitReview(success: String, failure: String, update: suspend () -> Unit) {
        set(current.copy(writing = true))
        viewModelScope.launch {
            try {
                write(failure) {
                    update()
                    refreshToday()
                    set(current.copy(message = success))
                }
            } finally {
                set(current.copy(writing = false))
            }
        }
    }

    fun leaveScreen() {
        stopPlayback()
        cancelRecording("أُلغي التسجيل عند مغادرة الشاشة.")
        val hadPending = current.pending
        val deleted = audio.discardPending()
        set(current.copy(
            pending = audio.hasPending(current.range),
            message = when {
                !deleted -> "تعذّر حذف التسجيل المؤقت."
                hadPending -> "حُذف التسجيل المؤقت عند مغادرة الشاشة."
                else -> current.message
            },
        ))
    }

    override fun onCleared() {
        leaveScreen()
        super.onCleared()
    }

    private fun stopPlayback() {
        audio.stopPlayback()
        set(current.copy(playback = Playback.Idle))
    }

    private fun newSession() {
        sessionId = UUID.randomUUID().toString()
    }

    private suspend fun write(failure: String, operation: suspend () -> Unit) {
        try {
            operation()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            set(current.copy(message = failure))
        }
    }

    private val current get() = state.value
    private fun set(next: PracticeState) { mutableState.value = next }
}
