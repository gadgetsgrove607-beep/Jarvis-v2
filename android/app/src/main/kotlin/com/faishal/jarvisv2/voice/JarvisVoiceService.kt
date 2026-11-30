package com.faishal.jarvisv2.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.app.ServiceCompat
import java.util.Locale

class JarvisVoiceService : Service() {
    companion object {
        const val ACTION_MANUAL = "jarvis.manual"
        private const val CHANNEL = "jarvis.voice"
        private const val ID = 2402
    }

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var listening = false
    private var manual = false
    private val handler by lazy { Handler(mainLooper) }
    private val wakeWords = listOf(
        "hey jarvis",
        "hi jarvis",
        "hii jarvis",
        "hello jarvis",
        "jarvis"
    )

    override fun onCreate() {
        super.onCreate()
        createChannel()

        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("JARVIS")
            .setContentText("Voice engine active")
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 29) {
            ServiceCompat.startForeground(
                this,
                ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(ID, notification)
        }

        tts = TextToSpeech(this) {
            if (it == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
            }
        }

        createRecognizer()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        manual = intent?.action == ACTION_MANUAL
        startRecognition()
        return START_STICKY
    }

    private fun createRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return

        recognizer =
            if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            } else {
                SpeechRecognizer.createSpeechRecognizer(this)
            }

        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                listening = true
                sendStatus(
                    "LISTENING",
                    if (manual) "Speak your command" else "Waiting for wake phrase"
                )
            }

            override fun onBeginningOfSpeech() {
                sendStatus("HEARING", "Speech detected")
            }

            override fun onRmsChanged(rmsdB: Float) = Unit

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                listening = false
            }

            override fun onError(error: Int) {
                listening = false
                sendStatus("READY", "Recognizer restarting")
                restart(500)
            }

            override fun onResults(results: Bundle?) {
                listening = false
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()

                if (manual) {
                    manual = false
                    if (text.isNotBlank()) sendCommand(text)
                    restart(400)
                } else if (isWake(text)) {
                    manual = true
                    sendStatus("WAKE", "Jarvis detected")
                    tts?.speak(
                        "Yes?",
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "jarvis"
                    )
                    restart(700)
                } else {
                    restart(250)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
    }

    private fun isWake(text: String): Boolean {
        val normalized = text
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        return wakeWords.any {
            normalized == it ||
                normalized.endsWith(" $it") ||
                normalized.contains("$it ")
        }
    }

    private fun startRecognition() {
        if (recognizer == null || listening) return

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                Locale.US.toLanguageTag()
            )
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }

        try {
            recognizer?.startListening(intent)
        } catch (_: Exception) {
            restart(1000)
        }
    }

    private fun restart(ms: Long) {
        handler.postDelayed({ startRecognition() }, ms)
    }

    private fun sendStatus(status: String, detail: String) {
        sendBroadcast(
            Intent("jarvis.v2.STATUS")
                .setPackage(packageName)
                .apply {
                    putExtra("status", status)
                    putExtra("detail", detail)
                    putExtra("running", true)
                }
        )
    }

    private fun sendCommand(text: String) {
        sendBroadcast(
            Intent("jarvis.v2.COMMAND")
                .setPackage(packageName)
                .apply {
                    putExtra("command", text)
                }
        )
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(
                    NotificationChannel(
                        CHANNEL,
                        "JARVIS Voice",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
