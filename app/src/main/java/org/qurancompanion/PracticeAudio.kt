package org.qurancompanion

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.system.ErrnoException
import android.system.Os
import java.io.File

internal class PracticeAudio(private val context: Context) {
    private data class Recording(val recorder: MediaRecorder, val draft: File)

    private var player: MediaPlayer? = null
    private var recording: Recording? = null
    private val directory = context.noBackupFilesDir
    private val referenceAssets by lazy { context.assets.list("reference").orEmpty().toSet() }

    init {
        removeStaleDrafts(directory)
    }

    private fun attempt(verse: Int) = File(directory, "recitation-$verse.m4a")

    fun hasAttempt(verse: Int) = attempt(verse).isFile

    fun playReference(verse: Int, repeat: Boolean, onEnded: () -> Unit, onError: () -> Unit) {
        val asset = checkNotNull(referenceAsset(verse))
        play(repeat, onEnded, onError) {
            context.assets.openFd("reference/$asset").use {
                setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
        }
    }

    fun referenceScope(verse: Int): String? = when (referenceAsset(verse)) {
        null -> null
        SURAH_ASSET -> "السورة كاملة"
        else -> "الآية"
    }

    private fun referenceAsset(verse: Int): String? {
        val verseAsset = "$verse.mp3"
        return when {
            verseAsset in referenceAssets -> verseAsset
            SURAH_ASSET in referenceAssets -> SURAH_ASSET
            else -> null
        }
    }

    fun playAttempt(verse: Int, onEnded: () -> Unit, onError: () -> Unit) {
        play(false, onEnded, onError) { setDataSource(attempt(verse).absolutePath) }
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
            next.isLooping = repeat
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

    fun finishRecording(verse: Int): Boolean {
        val current = recording ?: return false
        recording = null
        return try {
            try {
                current.recorder.stop()
            } finally {
                current.recorder.release()
            }
            if (current.draft.length() == 0L) return false
            Os.rename(current.draft.path, attempt(verse).path)
            true
        } catch (_: ErrnoException) {
            false
        } catch (_: RuntimeException) {
            false
        } finally {
            current.draft.delete()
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

    fun deleteAttempt(verse: Int): Boolean {
        stopPlayback()
        val file = attempt(verse)
        return !file.exists() || file.delete()
    }

    private companion object {
        const val SURAH_ASSET = "al-ikhlas.ogg"
        const val DRAFT_PREFIX = "recitation-in-progress"
        const val AUDIO_SUFFIX = ".m4a"
        var draftsCleaned = false

        @Synchronized
        fun removeStaleDrafts(directory: File) {
            if (draftsCleaned) return
            directory.listFiles { _, name ->
                name.startsWith(DRAFT_PREFIX) && name.endsWith(AUDIO_SUFFIX)
            }?.forEach { it.delete() }
            draftsCleaned = true
        }
    }
}
