package com.ahmedbadr.myai

import android.content.Context
import android.media.MediaPlayer
import java.io.File
import java.io.IOException

/**
 * Plays a generated WAV from app cache and removes it when playback ends,
 * is stopped, or the owner is disposed.
 */
class TtsAudioPlayer(context: Context) {
    private val cacheDir = context.applicationContext.cacheDir
    private var mediaPlayer: MediaPlayer? = null
    private var audioFile: File? = null
    private var playbackGeneration = 0

    init {
        cacheDir.listFiles { file -> file.name.startsWith("myai-tts-") && file.name.endsWith(".wav") }
            ?.forEach { runCatching { it.delete() } }
    }

    fun play(
        wavBytes: ByteArray,
        onStarted: () -> Unit,
        onCompleted: () -> Unit,
        onError: (Throwable) -> Unit
    ) {
        stop()
        val generation = ++playbackGeneration
        if (wavBytes.isEmpty()) {
            onError(IOException("Generated audio is empty"))
            return
        }
        try {
            val createdFile = File.createTempFile("myai-tts-", ".wav", cacheDir)
            audioFile = createdFile
            createdFile.writeBytes(wavBytes)
            val player = MediaPlayer()
            mediaPlayer = player
            player.setDataSource(createdFile.absolutePath)
            player.setOnPreparedListener {
                if (generation != playbackGeneration) return@setOnPreparedListener
                onStarted()
                it.start()
            }
            player.setOnCompletionListener {
                if (generation == playbackGeneration) {
                    releaseCurrent()
                    onCompleted()
                }
            }
            player.setOnErrorListener { _, what, extra ->
                if (generation == playbackGeneration) {
                    releaseCurrent()
                    onError(IOException("Audio playback failed ($what/$extra)"))
                }
                true
            }
            player.prepareAsync()
        } catch (error: Exception) {
            releaseCurrent()
            onError(error)
        } finally {
            wavBytes.fill(0)
        }
    }

    fun stop() {
        playbackGeneration++
        releaseCurrent()
    }

    fun release() {
        stop()
    }

    private fun releaseCurrent() {
        mediaPlayer?.let { player ->
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.reset() }
            runCatching { player.release() }
        }
        mediaPlayer = null
        audioFile?.let { runCatching { it.delete() } }
        audioFile = null
    }
}
