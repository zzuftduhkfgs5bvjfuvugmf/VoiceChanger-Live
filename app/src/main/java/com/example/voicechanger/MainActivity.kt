package com.example.voicechanger

import android.Manifest
import android.content.pm.PackageManager
import android.media.*
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlin.math.max

class MainActivity : ComponentActivity() {
    private var audioJob: Job? = null
    private var recorder: AudioRecord? = null
    private var player: AudioTrack? = null
    private var requestedPitch = 1.0f

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startAudio()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var running by remember { mutableStateOf(false) }
            var pitch by remember { mutableFloatStateOf(1.0f) }
            var status by remember { mutableStateOf("Bereit – bitte Kopfhörer anschließen.") }

            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Text("Voice Changer Live", style = MaterialTheme.typography.headlineMedium)
                        Text("Deine Stimme in Echtzeit", style = MaterialTheme.typography.bodyLarge)
                        Text(if (running) "● LIVE" else "○ BEREIT",
                            color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (running) {
                                    stopAudio()
                                    running = false
                                    status = "Audio gestoppt."
                                } else if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                    requestedPitch = pitch
                                    startAudio()
                                    running = audioJob?.isActive == true
                                    status = if (running) "Mikrofon wird live wiedergegeben." else "Audio konnte nicht gestartet werden."
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    status = "Mikrofonzugriff bitte erlauben und erneut starten."
                                }
                            }
                        ) { Text(if (running) "Stimme stoppen" else "Live-Stimme starten") }

                        Text("Stimmhöhe: ${"%.2f".format(pitch)}×")
                        Slider(
                            value = pitch,
                            onValueChange = { pitch = it; requestedPitch = it; if (running) updatePitch(it) },
                            valueRange = 0.7f..1.5f
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tiefer")
                            Text("Höher")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0.8f, 1.0f, 1.25f).forEach { value ->
                                OutlinedButton(onClick = {
                                    pitch = value
                                    requestedPitch = value
                                    if (running) updatePitch(value)
                                }) {
                                    Text(when (value) { 0.8f -> "Tief"; 1.0f -> "Normal"; else -> "Hoch" })
                                }
                            }
                        }
                        Text(status, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Der Effekt wird auf die Audioausgabe dieser App angewendet. Android erlaubt damit keine automatische Stimmenänderung in normalen Telefonaten oder anderen Apps. Verwende Kopfhörer, um Rückkopplungen zu vermeiden.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    private fun startAudio() {
        if (audioJob?.isActive == true) return
        val rate = 44100
        val inputMin = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val outputMin = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (inputMin <= 0 || outputMin <= 0) return
        val size = max(inputMin, outputMin) * 2

        recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, rate,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size
        )
        player = AudioTrack(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
            AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
            size, AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE
        )
        if (recorder?.state != AudioRecord.STATE_INITIALIZED || player?.state != AudioTrack.STATE_INITIALIZED) {
            stopAudio()
            return
        }
        updatePitch(requestedPitch)
        try {
            recorder?.startRecording()
            player?.play()
        } catch (_: Exception) {
            stopAudio()
            return
        }

        audioJob = CoroutineScope(Dispatchers.IO).launch {
            val samples = ShortArray(size / 2)
            while (isActive) {
                val n = recorder?.read(samples, 0, samples.size) ?: -1
                if (n > 0) player?.write(samples, 0, n)
                else if (n < 0) break
            }
        }
    }

    private fun updatePitch(value: Float) {
        try {
            player?.playbackParams = PlaybackParams().setSpeed(value).setPitch(value)
        } catch (_: Exception) { }
    }

    private fun stopAudio() {
        audioJob?.cancel()
        audioJob = null
        try { recorder?.stop() } catch (_: Exception) { }
        try { player?.pause(); player?.flush(); player?.stop() } catch (_: Exception) { }
        recorder?.release()
        player?.release()
        recorder = null
        player = null
    }

    override fun onDestroy() {
        stopAudio()
        super.onDestroy()
    }
}
