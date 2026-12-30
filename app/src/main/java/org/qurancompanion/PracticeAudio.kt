package org.qurancompanion

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

internal class PracticeAudio(private val context: Context) {
    private data class Recording(val recorder: MediaRecorder, val draft: File)

    private var player: MediaPlayer? = null
    private var recording: Recording? = null
    private val directory = context.noBackupFilesDir
    private var pending: Pair<VerseRange, File>? = null

    init {
        removeStaleDrafts(directory)
    }

    private fun attempt(range: VerseRange, suffixType: String = ".audio"): File {
        val suffix = if (range.firstKey == range.lastKey) "${range.firstKey}" else "${range.firstKey}-${range.lastKey}"
        return File(directory, "recitation-$suffix$suffixType")
    }

    // MediaPlayer detects PCM WAV and legacy AAC from their headers.
    private fun saved(range: VerseRange) = attempt(range).takeIf { it.isFile } ?: attempt(range, AUDIO_SUFFIX)

    fun hasAttempt(range: VerseRange) = saved(range).isFile

    fun waveDraft() = File.createTempFile(DRAFT_PREFIX, ".wav", directory)

    fun acceptWave(range: VerseRange, draft: File): Boolean {
        if (draft.length() <= 44L || !discardPending()) return false
        pending = range to draft
        return true
    }
    fun hasPending(range: VerseRange) = pending?.first == range

    fun playReference(clips: List<String>, repeat: Boolean, onEnded: () -> Unit, onError: () -> Unit) {
        require(clips.isNotEmpty())
        fun playClip(index: Int) {
            val advance = {
                try {
                    when {
                        index < clips.lastIndex -> playClip(index + 1)
                        repeat && clips.size > 1 -> playClip(0)
                        else -> onEnded()
                    }
                } catch (_: Exception) {
                    onError()
                }
            }
            play(repeat && clips.size == 1, advance, onError) {
                context.assets.openFd(clips[index]).use {
                    setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
            }
        }
        playClip(0)
    }

    fun playAttempt(range: VerseRange, usePending: Boolean, onEnded: () -> Unit, onError: () -> Unit) {
        val file = if (usePending) checkNotNull(pending?.takeIf { it.first == range }).second else saved(range)
        play(false, onEnded, onError) { setDataSource(file.absolutePath) }
    }

    private fun play(
        repeat: Boolean,
        onEnded: () -> Unit,
        onError: () -> Unit,
        source: MediaPlayer.() -> Unit,
    ) {
        stopPlayback()
        val next = MediaPlayer()
        player = next
        try {
            next.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            next.source()
            next.setOnCompletionListener { completed ->
                if (player !== completed) return@setOnCompletionListener
                stopPlayback()
                onEnded()
            }
            next.setOnErrorListener { failed, _, _ ->
                if (player === failed) {
                    stopPlayback()
                    onError()
                }
                true
            }
            next.setOnPreparedListener { prepared ->
                if (player !== prepared) return@setOnPreparedListener
                try {
                    prepared.isLooping = repeat
                    prepared.start()
                } catch (_: IllegalStateException) {
                    stopPlayback()
                    onError()
                }
            }
            next.prepareAsync()
        } catch (error: Exception) {
            stopPlayback()
            throw error
        }
    }

    fun stopPlayback() {
        val current = player
        player = null
        current?.release()
    }

    @Suppress("DEPRECATION")
    fun startRecording(onError: () -> Unit) {
        check(recording == null)
        stopPlayback()
        val draft = File.createTempFile(DRAFT_PREFIX, AUDIO_SUFFIX, directory)
        var recorder: MediaRecorder? = null
        try {
            val next = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
            recorder = next
            next.setAudioSource(MediaRecorder.AudioSource.MIC)
            next.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            next.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            next.setOutputFile(draft.absolutePath)
            next.setOnErrorListener { failed, _, _ ->
                if (recording?.recorder !== failed) return@setOnErrorListener
                discardRecording()
                onError()
            }
            next.prepare()
            next.start()
            recording = Recording(next, draft)
        } catch (error: Exception) {
            try {
                recorder?.release()
            } finally {
                draft.delete()
            }
            throw error
        }
    }

    fun finishRecording(range: VerseRange): Boolean {
        val current = recording ?: return false
        recording = null
        var completed = false
        return try {
            try {
                current.recorder.stop()
            } finally {
                current.recorder.release()
            }
            if (current.draft.length() == 0L) return false
            if (!discardPending()) return false
            pending = range to current.draft
            completed = true
            true
        } catch (_: RuntimeException) {
            false
        } finally {
            if (!completed) current.draft.delete()
        }
    }

    fun discardRecording() {
        val current = recording ?: return
        recording = null
        try {
            current.recorder.release()
        } finally {
            current.draft.delete()
        }
    }

    fun keepPending(range: VerseRange): Boolean {
        stopPlayback()
        val draft = pending?.takeIf { it.first == range }?.second ?: return false
        // Both paths are in noBackupFilesDir. A failed move leaves the
        // previous attempt reachable, and the draft available for retry.
        val target = attempt(range)
        val legacy = attempt(range, AUDIO_SUFFIX)
        if (!target.exists() && legacy.isFile && !legacy.renameTo(target)) return false
        if (!draft.renameTo(target)) return false
        pending = null
        return true
    }

    fun discardPending(): Boolean {
        val file = pending?.second ?: return true
        if (!file.delete() && file.exists()) return false
        pending = null
        return true
    }

    fun deleteAttempt(range: VerseRange): Boolean {
        stopPlayback()
        val file = saved(range)
        return !file.exists() || file.delete()
    }

    private companion object {
        const val DRAFT_PREFIX = "recitation-in-progress"
        const val AUDIO_SUFFIX = ".m4a"
        var draftsCleaned = false

        @Synchronized
        fun removeStaleDrafts(directory: File) {
            if (draftsCleaned) return
            directory.listFiles { _, name ->
                name.startsWith(DRAFT_PREFIX) && (name.endsWith(AUDIO_SUFFIX) || name.endsWith(".wav"))
            }?.forEach { it.delete() }
            draftsCleaned = true
        }
    }
}
