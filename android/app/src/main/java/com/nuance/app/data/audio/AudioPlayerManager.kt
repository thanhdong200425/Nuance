package com.nuance.app.data.audio

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.runtime.Immutable
import com.nuance.app.data.model.Accent
import com.nuance.app.data.remote.NuanceApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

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
    private val downloadLocks = ConcurrentHashMap<String, Mutex>()
    private val playGeneration = AtomicLong(0L)
    private var mediaPlayer: MediaPlayer? = null

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    /**
     * Plays cached MP3 offline if present; otherwise downloads from [audioUrl] if supplied
     * or fetches via /v1/tts, persists locally, and plays.
     */
    suspend fun play(
        text: String,
        accent: Accent,
        baseUrl: String,
        token: String,
        audioUrl: String? = null,
    ): String? {
        val normalized = text.trim()
        if (normalized.isEmpty()) return null

        val playbackKey = AudioPlaybackState.keyFor(normalized, accent)
        if (_state.value.playingKey == playbackKey) {
            stop()
            return null
        }

        stop()
        val gen = playGeneration.incrementAndGet()
        val file = cacheFileFor(normalized, accent)
        var fetchedAudioKey: String? = null

        try {
            if (!file.exists() || file.length() == 0L) {
                _state.value = AudioPlaybackState(loadingKey = playbackKey)
            }
            fetchedAudioKey = ensureCachedFile(
                playbackKey = playbackKey,
                normalized = normalized,
                accent = accent,
                file = file,
                baseUrl = baseUrl,
                token = token,
                audioUrl = audioUrl,
            )

            if (playGeneration.get() != gen) {
                return fetchedAudioKey
            }

            withContext(Dispatchers.Main) {
                if (playGeneration.get() != gen) return@withContext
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (playGeneration.get() == gen) {
                _state.value = AudioPlaybackState(
                    error = e.message ?: "Không thể phát âm thanh.",
                )
            }
        }
        return fetchedAudioKey
    }

    /**
     * Downloads a pre-warmed audio file into the local cache without starting playback.
     */
    suspend fun prefetchFromUrl(
        text: String,
        accent: Accent,
        audioUrl: String,
        baseUrl: String,
        token: String,
    ) {
        val normalized = text.trim()
        if (normalized.isEmpty() || audioUrl.isBlank()) return
        val playbackKey = AudioPlaybackState.keyFor(normalized, accent)
        val file = cacheFileFor(normalized, accent)
        if (file.exists() && file.length() > 0L) return

        try {
            ensureCachedFile(
                playbackKey = playbackKey,
                normalized = normalized,
                accent = accent,
                file = file,
                baseUrl = baseUrl,
                token = token,
                audioUrl = audioUrl,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Prefetch is best-effort; playback retries on demand.
        }
    }

    private suspend fun ensureCachedFile(
        playbackKey: String,
        normalized: String,
        accent: Accent,
        file: File,
        baseUrl: String,
        token: String,
        audioUrl: String?,
    ): String? {
        val lock = downloadLocks.computeIfAbsent(playbackKey) { Mutex() }
        return lock.withLock {
            if (file.exists() && file.length() > 0L) return@withLock null
            var fetchedAudioKey: String? = null
            val targetUrl = if (!audioUrl.isNullOrBlank()) {
                audioUrl
            } else {
                val tts = apiClient.fetchTts(
                    baseUrl = baseUrl,
                    token = token,
                    request = com.nuance.app.data.model.TtsRequest(text = normalized, accent = accent),
                )
                fetchedAudioKey = tts.audioKey
                tts.audioUrl
            }
            val bytes = apiClient.downloadAudio(baseUrl, token, targetUrl)
            withContext(Dispatchers.IO) {
                cacheDir.mkdirs()
                val tmp = File.createTempFile("${file.nameWithoutExtension}_", ".tmp", cacheDir)
                try {
                    tmp.writeBytes(bytes)
                    if (!tmp.renameTo(file)) {
                        tmp.copyTo(file, overwrite = true)
                        tmp.delete()
                    }
                } catch (e: Throwable) {
                    tmp.delete()
                    throw e
                }
            }
            fetchedAudioKey
        }
    }

    fun stop() {
        playGeneration.incrementAndGet()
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
