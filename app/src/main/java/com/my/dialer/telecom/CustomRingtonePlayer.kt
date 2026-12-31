package com.my.dialer.telecom

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import com.my.dialer.data.DialerPreferences

object CustomRingtonePlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var fallbackRingtone: Ringtone? = null

    @Volatile
    var isPlaying: Boolean = false
        private set

    fun startForIncomingCall(c: Context) {
        val uriStr = DialerPreferences.getCustomRingtoneUri(c) ?: return
        val am = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am != null && am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        playInternal(c.applicationContext, uriStr, loop = true)
    }

    fun preview(c: Context, uriStr: String): Boolean {
        if (isPlaying) {
            stop()
            return false
        }
        playInternal(c.applicationContext, uriStr, loop = false)
        return isPlaying
    }

    private fun playInternal(appCtx: Context, uriStr: String, loop: Boolean) {
        stop()
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return
        val startedMp = runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(appCtx, uri)
                isLooping = loop
                setOnCompletionListener { if (!loop) stop() }
                setOnErrorListener { _, _, _ -> stop(); true }
                prepare()
                start()
            }
            mediaPlayer = mp
            isPlaying = true
            true
        }.getOrDefault(false)

        if (!startedMp) {
            runCatching {
                val rt = RingtoneManager.getRingtone(appCtx, uri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    rt?.isLooping = loop
                }
                rt?.play()
                fallbackRingtone = rt
                isPlaying = rt != null
            }
        }
    }

    @Synchronized
    fun stop() {
        isPlaying = false
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
        runCatching { fallbackRingtone?.stop() }
        fallbackRingtone = null
    }
}
