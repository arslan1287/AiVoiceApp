package com.example.audio

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import de.sciss.jump3r.Main as Jump3rMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.min

data class PlaybackState(
    val isPlaying: Boolean = false,
    val isLoaded: Boolean = false,
    val trackTitle: String = "",
    val activeSceneIndex: Int? = null,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val waveformBars: List<Float> = List(32) { 0.15f }
)

data class ExportResult(
    val fileName: String,
    val shareUri: Uri,
    val savedToMediaStore: Boolean
)

class AudioEngine(private val appContext: Context) {

    private val audioRootDir = File(appContext.filesDir, "audio").apply { mkdirs() }
    private val exportDir = File(appContext.cacheDir, "exports").apply { mkdirs() }

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var currentPcmBars: List<Float> = List(32) { 0.18f }

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    fun scenePcmFile(projectKey: String, sceneIndex: Int): File {
        val dir = File(audioRootDir, sanitizeKey(projectKey)).apply { mkdirs() }
        return File(dir, "scene_$sceneIndex.pcm")
    }

    fun previewPcmFile(voiceId: String): File {
        val dir = File(audioRootDir, "previews").apply { mkdirs() }
        return File(dir, "preview_${sanitizeKey(voiceId)}.pcm")
    }

    fun combinedPcmFile(projectKey: String): File {
        val dir = File(audioRootDir, sanitizeKey(projectKey)).apply { mkdirs() }
        return File(dir, "combined_master.pcm")
    }

    suspend fun savePcm(file: File, pcmBytes: ByteArray) = withContext(Dispatchers.IO) {
        file.parentFile?.mkdirs()
        file.writeBytes(pcmBytes)
    }

    suspend fun loadPcmIfExists(file: File): ByteArray? = withContext(Dispatchers.IO) {
        if (file.exists() && file.length() > 0L) file.readBytes() else null
    }

    suspend fun stitchScenePcm(
        scenePcmList: List<ByteArray>,
        pauseStyle: String,
        sampleRate: Int = 24000
    ): ByteArray = withContext(Dispatchers.IO) {
        val gapMs = when (pauseStyle) {
            "Minimal" -> 220L
            "Dramatic Beats" -> 680L
            else -> 420L
        }
        val gapByteCount = (((sampleRate * gapMs) / 1000L) * 2L).toInt().let { it - (it % 2) }
        val silenceGap = ByteArray(gapByteCount)
        val out = ByteArrayOutputStream()
        scenePcmList.forEachIndexed { idx, bytes ->
            out.write(bytes)
            if (idx < scenePcmList.lastIndex && gapByteCount > 0) {
                out.write(silenceGap)
            }
        }
        out.toByteArray()
    }

    suspend fun playPcm(
        pcmBytes: ByteArray,
        title: String,
        activeSceneIndex: Int?,
        speed: Float,
        pitch: Float,
        scope: CoroutineScope,
        sampleRate: Int = 24000
    ) {
        val wavFile = File(exportDir, "playback_temp.wav")
        withContext(Dispatchers.IO) {
            writeWavFile(pcmBytes, wavFile, sampleRate)
            currentPcmBars = computeWaveformBars(pcmBytes, 32)
        }

        withContext(Dispatchers.Main) {
            stopInternal(resetTrack = false)
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(wavFile.absolutePath)
                prepare()
                try {
                    val safeSpeed = speed.coerceIn(0.6f, 1.5f)
                    val safePitch = pitch.coerceIn(0.75f, 1.35f)
                    playbackParams = PlaybackParams().apply {
                        this.speed = safeSpeed
                        this.pitch = safePitch
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "PlaybackParams unsupported on device: ${e.message}")
                }
                setOnCompletionListener {
                    progressJob?.cancel()
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = false,
                        currentPositionMs = _playbackState.value.durationMs
                    )
                }
                start()
            }
            mediaPlayer = player
            _playbackState.value = PlaybackState(
                isPlaying = true,
                isLoaded = true,
                trackTitle = title,
                activeSceneIndex = activeSceneIndex,
                currentPositionMs = 0L,
                durationMs = player.duration.toLong().coerceAtLeast(1L),
                speed = speed,
                pitch = pitch,
                waveformBars = currentPcmBars
            )
            startProgressTicker(scope)
        }
    }

    fun togglePlayPause(scope: CoroutineScope) {
        val player = mediaPlayer ?: return
        if (player.isPlaying) {
            player.pause()
            progressJob?.cancel()
            _playbackState.value = _playbackState.value.copy(isPlaying = false)
        } else {
            if (player.currentPosition >= player.duration - 80) {
                player.seekTo(0)
            }
            player.start()
            _playbackState.value = _playbackState.value.copy(isPlaying = true)
            startProgressTicker(scope)
        }
    }

    fun seekTo(positionMs: Long) {
        val player = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0L, player.duration.toLong().coerceAtLeast(0L))
        player.seekTo(clamped.toInt())
        _playbackState.value = _playbackState.value.copy(currentPositionMs = clamped)
    }

    fun updateLiveSpeedPitch(speed: Float, pitch: Float) {
        val player = mediaPlayer
        if (player != null) {
            try {
                val wasPlaying = player.isPlaying
                player.playbackParams = PlaybackParams().apply {
                    this.speed = speed.coerceIn(0.6f, 1.5f)
                    this.pitch = pitch.coerceIn(0.75f, 1.35f)
                }
                if (!wasPlaying && player.isPlaying) {
                    player.pause()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed updating live playback params: ${e.message}")
            }
        }
        _playbackState.value = _playbackState.value.copy(speed = speed, pitch = pitch)
    }

    fun stop() {
        stopInternal(resetTrack = true)
    }

    private fun stopInternal(resetTrack: Boolean) {
        progressJob?.cancel()
        progressJob = null
        mediaPlayer?.let { player ->
            try {
                if (player.isPlaying) player.stop()
            } catch (_: Exception) {
            }
            player.release()
        }
        mediaPlayer = null
        if (resetTrack) {
            _playbackState.value = PlaybackState()
        }
    }

    private fun startProgressTicker(scope: CoroutineScope) {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val player = mediaPlayer ?: break
                if (!player.isPlaying) break
                _playbackState.value = _playbackState.value.copy(
                    currentPositionMs = player.currentPosition.toLong().coerceAtLeast(0L),
                    durationMs = player.duration.toLong().coerceAtLeast(1L),
                    isPlaying = true
                )
                delay(65L)
            }
        }
    }

    suspend fun exportMp3(
        pcmBytes: ByteArray,
        title: String,
        sampleRate: Int = 24000
    ): ExportResult = withContext(Dispatchers.IO) {
        val safeTitle = title
            .replace(Regex("[^a-zA-Z0-9_\\- ]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .ifBlank { "ai_reaction_voiceover" }
            .take(40)
        val fileName = "${safeTitle}_${System.currentTimeMillis() / 1000}.mp3"
        val outFile = File(exportDir, fileName)

        encodePcmToMp3(pcmBytes, outFile, sampleRate)

        var savedToMediaStore = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                    put(
                        MediaStore.Audio.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_MUSIC}/AI Reaction Studio"
                    )
                    put(MediaStore.Audio.Media.IS_MUSIC, 1)
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val resolver = appContext.contentResolver
                val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val itemUri = resolver.insert(collection, values)
                if (itemUri != null) {
                    resolver.openOutputStream(itemUri)?.use { os ->
                        outFile.inputStream().use { input -> input.copyTo(os) }
                    }
                    values.clear()
                    values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                    savedToMediaStore = true
                }
            } catch (e: Exception) {
                Log.w(TAG, "MediaStore insert failed, using FileProvider share URI: ${e.message}")
            }
        }

        val shareUri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            outFile
        )

        ExportResult(
            fileName = fileName,
            shareUri = shareUri,
            savedToMediaStore = savedToMediaStore
        )
    }

    fun buildShareMp3Intent(exportResult: ExportResult): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/mpeg"
            putExtra(Intent.EXTRA_STREAM, exportResult.shareUri)
            putExtra(Intent.EXTRA_SUBJECT, exportResult.fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Export MP3 Voiceover").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun encodePcmToMp3(pcmBytes: ByteArray, outFile: File, sampleRate: Int) {
        val tempWav = File(exportDir, "encode_source_${System.nanoTime()}.wav")
        try {
            writeWavFile(pcmBytes, tempWav, sampleRate)
            val exitCode = Jump3rMain().run(
                arrayOf(
                    "--silent",
                    "-b", "128",
                    "-q", "2",
                    tempWav.absolutePath,
                    outFile.absolutePath
                )
            )
            if (exitCode != 0 || !outFile.exists() || outFile.length() == 0L) {
                throw IllegalStateException("MP3 encoding failed (code $exitCode)")
            }
        } finally {
            tempWav.delete()
        }
    }

    private fun writeWavFile(pcmBytes: ByteArray, outFile: File, sampleRate: Int) {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val dataSize = pcmBytes.size
        val chunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * bitsPerSample / 8).toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            fos.write(pcmBytes)
        }
    }

    private fun computeWaveformBars(pcmBytes: ByteArray, barCount: Int): List<Float> {
        val totalSamples = pcmBytes.size / 2
        if (totalSamples <= 0) return List(barCount) { 0.2f }
        val step = (totalSamples / barCount).coerceAtLeast(1)
        val buffer = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        val raw = (0 until barCount).map { barIdx ->
            val start = barIdx * step
            val end = min(totalSamples, start + step)
            var peak = 0
            val stride = ((end - start) / 24).coerceAtLeast(1)
            var i = start
            while (i < end) {
                val sample = abs(buffer.getShort(i * 2).toInt())
                if (sample > peak) peak = sample
                i += stride
            }
            (peak / 32768f).coerceIn(0.12f, 1.0f)
        }
        val maxPeak = raw.maxOrNull()?.coerceAtLeast(0.15f) ?: 1.0f
        return raw.map { (it / maxPeak).coerceIn(0.14f, 1.0f) }
    }

    private fun sanitizeKey(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "draft" }

    private companion object {
        const val TAG = "AudioEngine"
    }
}
