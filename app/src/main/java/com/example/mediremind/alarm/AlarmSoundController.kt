package com.example.mediremind.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.mediremind.R

object AlarmSoundController {
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    @Synchronized
    fun start(context: Context) {
        val appContext = context.applicationContext
        startRingtone(appContext)
        startVibration(appContext)
    }

    @Synchronized
    fun stop() {
        mediaPlayer?.release()
        mediaPlayer = null
        vibrator?.cancel()
        vibrator = null
    }

    private fun startRingtone(context: Context) {
        mediaPlayer?.release()

        val alarmUri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
        mediaPlayer = alarmUri?.let { runCatching { playRingtone(context, it) }.getOrNull() }
            ?: playRingtone(context, null)
    }

    private fun playRingtone(context: Context, uri: Uri?): MediaPlayer {
        val player = MediaPlayer()
        try {
            player.setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build())
            if (uri != null) {
                player.setDataSource(context, uri)
            } else {
                context.resources.openRawResourceFd(R.raw.reminder_ting).use {
                    player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
            }
            player.isLooping = true
            player.prepare()
            player.start()
            return player
        } catch (failure: Exception) {
            player.release()
            throw failure
        }
    }

    private fun startVibration(context: Context) {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }

        val pattern = longArrayOf(0, 900, 350, 900, 350)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(
                VibrationEffect.createWaveform(pattern, 0)
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, 0)
        }
    }
}
