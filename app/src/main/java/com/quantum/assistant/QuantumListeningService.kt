package com.quantum.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import java.util.Locale

class QuantumListeningService : Service() {
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var armedUntil = 0L
    private var restarting = false

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification("Ожидаю фразу «Квантум»"))
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateNotification("На устройстве нет службы распознавания речи")
            stopSelf()
            return START_NOT_STICKY
        }
        if (recognizer == null) recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        startListening()
        return START_STICKY
    }

    private fun startListening() {
        if (restarting || recognizer == null) return
        restarting = true
        handler.postDelayed({
            restarting = false
            try {
                recognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { updateNotification("Слушаю. Скажи «Квантум»") }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                    override fun onError(error: Int) { scheduleRestart() }
                    override fun onResults(results: Bundle?) {
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        handleSpeech(spoken)
                        scheduleRestart()
                    }
                })
                val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                }
                recognizer?.startListening(request)
            } catch (_: Exception) {
                scheduleRestart()
            }
        }, 450)
    }

    private fun scheduleRestart() {
        handler.removeCallbacksAndMessages(null)
        restarting = false
        handler.postDelayed({ startListening() }, 900)
    }

    private fun handleSpeech(raw: String) {
        val phrase = raw.lowercase(Locale("ru", "RU")).trim()
        if (phrase.isBlank()) return
        val wakeWords = listOf("квантум", "quantum", "квантом")
        val wake = wakeWords.firstOrNull { phrase.startsWith(it) }
        if (wake != null) {
            val command = phrase.removePrefix(wake).trim().trim(',', '.', ' ')
            if (command.isBlank()) {
                armedUntil = System.currentTimeMillis() + 15_000
                updateNotification("Я слушаю. Назови команду в течение 15 секунд")
            } else {
                executeCommand(command)
            }
        } else if (System.currentTimeMillis() < armedUntil) {
            armedUntil = 0L
            executeCommand(phrase)
        }
    }

    private fun executeCommand(command: String) {
        try {
            when {
                command.contains("ютуб") || command.contains("youtube") -> launch("com.google.android.youtube", "https://www.youtube.com")
                command.contains("карт") || command.contains("маршрут") -> launch("com.google.android.apps.maps", "https://www.google.com/maps")
                command.contains("браузер") || command.contains("интернет") -> launch("com.android.chrome", "https://www.google.com")
                command.contains("камер") -> startActivity(Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                command.contains("настройк") -> startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                command.startsWith("найди ") || command.startsWith("поиск ") || command.startsWith("ищи ") -> {
                    val query = command.substringAfter(' ').trim()
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                command.contains("погода") -> {
                    val q = if (command.contains("завтра")) "погода завтра" else "погода сейчас"
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                else -> updateNotification("Команда не распознана: $command")
            }
        } catch (_: Exception) {
            updateNotification("Android не разрешил открыть приложение из фона. Вызови QUANTUM как помощника.")
        }
    }

    private fun launch(packageName: String, url: String) {
        val app = packageManager.getLaunchIntentForPackage(packageName)
        val intent = (app ?: Intent(Intent.ACTION_VIEW, Uri.parse(url))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        updateNotification("Выполняю команду")
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "QUANTUM — фоновое прослушивание", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(message: String): Notification {
        val stop = PendingIntent.getService(this, 2, Intent(this, QuantumListeningService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 3, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("QUANTUM активен")
            .setContentText(message)
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Остановить", stop)
            .build()
    }

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(message))
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.quantum.assistant.STOP_LISTENING"
        private const val CHANNEL_ID = "quantum_background_voice"
        private const val NOTIFICATION_ID = 2048
    }
}
