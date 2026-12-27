package com.nuance.app.data.audio

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.runtime.Immutable
import com.nuance.app.data.model.Accent
import com.nuance.app.data.remote.NuanceApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

@Immutable
data class AudioPlaybackState(
    val loadingKey: String? = null,
    val playingKey: String? = null,
    val error: String? = null,
) {
    companion object {
        fun keyFor(text: String, accent: Accent): String =
            "${accent.name.lowercase()}|${text.trim().lowercase()}"
    }
}

class AudioPlayerManager(
    private val context: Context,
    private val apiClient: NuanceApiClient,
) {
    private val cacheDir = File(context.filesDir, "tts_cache").apply { mkdirs() }
    private var mediaPlayer: MediaPlayer? = null

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    /**
     * Plays cached MP3 offline if present; otherwise fetches from backend (ElevenLabs + R2 cache),
     * persists locally, and plays. Returns the backend audioKey when fetched.
     */
    suspend fun play(
        text: String,
        accent: Accent,
        baseUrl: String,
        token: String,
    ): String? {
        val normalized = text.trim()
        if (normalized.isEmpty()) return null

        val playbackKey = AudioPlaybackState.keyFor(normalized, accent)
        if (_state.value.playingKey == playbackKey) {
            stop()
            return null
        }

        stop()
        val file = cacheFileFor(normalized, accent)
        var fetchedAudioKey: String? = null

        try {
            if (!file.exists() || file.length() == 0L) {
                _state.value = AudioPlaybackState(loadingKey = playbackKey)
                val tts = apiClient.fetchTts(
                    baseUrl = baseUrl,
                    token = token,
                    request = com.nuance.app.data.model.TtsRequest(text = normalized, accent = accent),
                )
                fetchedAudioKey = tts.audioKey
                val bytes = apiClient.downloadAudio(baseUrl, token, tts.audioUrl)
                withContext(Dispatchers.IO) {
                    val tmp = File(file.parentFile, "${file.name}.tmp")
                    tmp.writeBytes(bytes)
                    tmp.renameTo(file)
                }
            }

            withContext(Dispatchers.Main) {
                val player = MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    setOnCompletionListener {
                        it.release()
                        if (mediaPlayer === it) mediaPlayer = null
                        _state.value = AudioPlaybackState()
                    }
                    setOnErrorListener { mp, _, _ ->
                        mp.release()
                        if (mediaPlayer === mp) mediaPlayer = null
                        _state.value = AudioPlaybackState(error = "Không phát được file âm thanh.")
                        true
                    }
                    prepare()
                    start()
                }
                mediaPlayer = player
                _state.value = AudioPlaybackState(playingKey = playbackKey)
            }
        } catch (e: Exception) {
            _state.value = AudioPlaybackState(
                error = e.message ?: "Không thể phát âm thanh.",
            )
        }
        return fetchedAudioKey
    }

    fun stop() {
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null
        _state.value = AudioPlaybackState()
    }

    private fun cacheFileFor(text: String, accent: Accent): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${accent.name.lowercase()}|${text.lowercase()}".toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return File(cacheDir, "${accent.name.lowercase()}_$hex.mp3")
    }
}
