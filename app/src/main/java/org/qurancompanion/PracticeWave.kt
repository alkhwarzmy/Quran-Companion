package org.qurancompanion

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The microphone supplies the same mono PCM to inference and the temporary recording. */
internal class PracticeWave {
    private val bytes = ByteBuffer.allocate(44 + 2 * RATE * LIMIT_SECONDS)
        .order(ByteOrder.LITTLE_ENDIAN).apply { position(44) }

    fun append(chunk: ShortArray, count: Int) {
        require(count in 0..chunk.size && count <= bytes.remaining() / 2)
        bytes.asShortBuffer().put(chunk, 0, count)
        bytes.position(bytes.position() + count * 2)
    }

    fun write(file: File): Boolean {
        val size = bytes.position() - 44
        if (size < RATE / 2) return false
        val header = bytes.duplicate().order(ByteOrder.LITTLE_ENDIAN).apply { position(0) }
        header.put("RIFF".toByteArray()).putInt(size + 36).put("WAVEfmt ".toByteArray())
            .putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(RATE * 2)
            .putShort(2).putShort(16).put("data".toByteArray()).putInt(size)
        file.outputStream().use { it.write(bytes.array(), 0, size + 44) }
        return true
    }

    companion object {
        const val RATE = 16000
        const val LIMIT_SECONDS = 120
    }
}
