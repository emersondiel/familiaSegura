package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sin

/**
 * Gerenciador de Alerta Sonoro de Emergência (Siren / Attention Call)
 * Utiliza USAGE_ALARM e STREAM_ALARM com FLAG_AUDIBILITY_ENFORCED para tocar
 * com volume elevado mesmo que o celular do membro esteja no modo silencioso ou vibracall.
 */
object SoundAlertManager {
    private const val TAG = "SoundAlertManager"

    private val _isAlertPlaying = MutableStateFlow(false)
    val isAlertPlaying: StateFlow<Boolean> = _isAlertPlaying.asStateFlow()

    private val _activeAlertTarget = MutableStateFlow<String?>(null)
    val activeAlertTarget: StateFlow<String?> = _activeAlertTarget.asStateFlow()

    private var alertJob: Job? = null
    private var activeRingtone: Ringtone? = null
    private var activeAudioTrack: AudioTrack? = null
    private var previousVolume: Int? = null

    fun triggerSoundAlert(
        context: Context,
        targetMemberName: String,
        durationSeconds: Int = 12,
        onFinished: () -> Unit = {}
    ) {
        stopSoundAlert(context)

        _isAlertPlaying.value = true
        _activeAlertTarget.value = targetMemberName

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

        alertJob = CoroutineScope(Dispatchers.Default).launch {
            try {
                // Eleva volume do canal de ALARME para garantir audibilidade no silencioso
                audioManager?.let { am ->
                    try {
                        previousVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
                        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                        am.setStreamVolume(AudioManager.STREAM_ALARM, maxVol, 0)
                    } catch (e: Exception) {
                        Log.w(TAG, "Não foi possível definir volume máximo do alarme: ${e.message}")
                    }
                }

                // Configura toque com USAGE_ALARM (ignora silencioso do sistema)
                val alarmUri: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

                val ringtone = RingtoneManager.getRingtone(context, alarmUri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    ringtone?.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setFlags(AudioAttributes.FLAG_AUDIBILITY_ENFORCED)
                        .build()
                } else {
                    @Suppress("DEPRECATION")
                    ringtone?.streamType = AudioManager.STREAM_ALARM
                }
                activeRingtone = ringtone
                ringtone?.play()

                // Síntese de sirene senoidal como garantia de som audível
                launch(Dispatchers.IO) {
                    playSynthesizedSiren()
                }

                // Vibração contínua em padrão de emergência
                val vibrationPattern = longArrayOf(0, 500, 200, 500, 200, 800)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createWaveform(vibrationPattern, 0))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(vibrationPattern, 0)
                }

                val startTime = System.currentTimeMillis()
                val endTime = startTime + (durationSeconds * 1000L)

                while (isActive && System.currentTimeMillis() < endTime && _isAlertPlaying.value) {
                    if (ringtone != null && !ringtone.isPlaying) {
                        ringtone.play()
                    }
                    delay(400)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao disparar aviso sonoro: ${e.message}", e)
            } finally {
                stopSoundAlert(context)
                onFinished()
            }
        }
    }

    private fun playSynthesizedSiren() {
        try {
            val sampleRate = 22050
            val minBufSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setFlags(AudioAttributes.FLAG_AUDIBILITY_ENFORCED)
                .build()

            val audioFormat = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val track = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(audioFormat)
                .setBufferSizeInBytes(minBufSize.coerceAtLeast(sampleRate))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            activeAudioTrack = track
            track.play()

            val buffer = ShortArray(1024)
            var phase = 0.0

            while (_isAlertPlaying.value) {
                val timeSec = System.currentTimeMillis() / 1000.0
                // Sirene oscilante entre 850Hz e 1350Hz a cada 0.7s
                val currentFreq = 1100.0 + 250.0 * sin(2.0 * Math.PI * timeSec / 0.7)
                val phaseIncrement = (2.0 * Math.PI * currentFreq) / sampleRate

                for (i in buffer.indices) {
                    buffer[i] = (sin(phase) * Short.MAX_VALUE * 0.85).toInt().toShort()
                    phase += phaseIncrement
                    if (phase > 2.0 * Math.PI) phase -= 2.0 * Math.PI
                }
                track.write(buffer, 0, buffer.size)
            }
            track.stop()
            track.release()
        } catch (_: Exception) {}
    }

    fun stopSoundAlert(context: Context? = null) {
        _isAlertPlaying.value = false
        _activeAlertTarget.value = null

        alertJob?.cancel()
        alertJob = null

        try {
            activeRingtone?.stop()
            activeRingtone = null
        } catch (_: Exception) {}

        try {
            activeAudioTrack?.stop()
            activeAudioTrack?.release()
            activeAudioTrack = null
        } catch (_: Exception) {}

        context?.let { ctx ->
            try {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vibratorManager = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vibratorManager?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                vibrator?.cancel()
            } catch (_: Exception) {}

            try {
                val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                previousVolume?.let { prev ->
                    audioManager?.setStreamVolume(AudioManager.STREAM_ALARM, prev, 0)
                }
                previousVolume = null
            } catch (_: Exception) {}
        }
    }
}
