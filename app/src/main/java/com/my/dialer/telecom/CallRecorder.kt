package com.my.dialer.telecom

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Safe MediaRecorder wrapper that cleans up empty/corrupt output files when recording fails.
 */
class CallRecorder {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    var isRecording: Boolean = false
        private set

    fun start(context: Context, callerPhone: String): Boolean {
        if (isRecording) return true
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "CallRecordings")
        if (!dir.exists() && !dir.mkdirs()) return false
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeNum = callerPhone.filter { it.isDigit() }.ifBlank { "unknown" }
        val file = File(dir, "Call_${safeNum}_$stamp.m4a")
        outputFile = file

        return try {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            isRecording = true
            true
        } catch (_: Exception) {
            runCatching { recorder?.release() }
            recorder = null
            outputFile?.let { if (it.exists()) it.delete() }
            outputFile = null
            isRecording = false
            false
        }
    }

    fun stop(): File? {
        if (!isRecording && recorder == null) return null
        val saved = outputFile
        val stoppedOk = runCatching { recorder?.stop(); true }.getOrDefault(false)
        runCatching { recorder?.release() }
        recorder = null
        outputFile = null
        isRecording = false
        if (!stoppedOk || saved == null || !saved.exists() || saved.length() == 0L) {
            saved?.delete()
            return null
        }
        return saved
    }
}
