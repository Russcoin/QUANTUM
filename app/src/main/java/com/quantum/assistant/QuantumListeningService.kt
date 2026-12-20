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
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import androidx.core.app.NotificationCompat
import java.util.Locale

class QuantumListeningService : Service(), TextToSpeech.OnInitListener {
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var armedUntil = 0L
    private var restarting = false
    private var tts: TextToSpeech? = null
    private var speaking = false
    private var stoppedByUser = false

    override fun onCreate() {
        super.onCreate()
        createChannel()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("ru", "RU"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) tts?.language = Locale.getDefault()
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) { speaking = true }
                override fun onDone(id: String?) { speaking = false; scheduleRestart() }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) { speaking = false; scheduleRestart() }
            })
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stoppedByUser = true
            stopSelf()
            return START_NOT_STICKY
        }
        stoppedByUser = false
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
        if (restarting || speaking || stoppedByUser || recognizer == null) return
        restarting = true
        handler.postDelayed({
            restarting = false
            try {
                recognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { updateNotification(if (armedUntil > System.currentTimeMillis()) "Жду команду…" else "Скажи «Квантум»") }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                    override fun onError(error: Int) { stopSelf() }
                    override fun onResults(results: Bundle?) {
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        handleSpeech(spoken)
                    }
                })
                val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                }
                recognizer?.startListening(request)
            } catch (_: Exception) { stopSelf() }
        }, 450)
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
        val answer = try {
            when {
                command in listOf("привет", "здравствуй", "доброе утро", "добрый день", "добрый вечер") ->
                    "Привет. Я QUANTUM. Чем помочь?"
                command.contains("помощь") || command == "что ты умеешь" ->
                    "Я открываю приложения, ищу информацию, сообщаю время и дату, открываю набор номера и сообщения."
                command.contains("который час") || command == "время" ->
                    "Сейчас " + SimpleDateFormat("HH:mm", Locale("ru", "RU")).format(Date())
                command.contains("какое сегодня число") || command == "дата" ->
                    "Сегодня " + SimpleDateFormat("d MMMM yyyy года", Locale("ru", "RU")).format(Date())
                command.contains("закрой ютуб") || command.contains("закрыть ютуб") ||
                    command.contains("выйди из ютуб") || command.contains("сверни ютуб") ||
                    command.contains("закрой youtube") || command.contains("сверни youtube") ||
                    command.contains("закрой приложение") || command.contains("на главный экран") ->
                    goHome("Сворачиваю приложение. Возвращаюсь на главный экран.")
                command.contains("ютуб") || command.contains("youtube") ->
                    launch("com.google.android.youtube", "https://www.youtube.com", "Открываю YouTube.")
                command.contains("карт") || command.contains("маршрут") ->
                    launch("com.google.android.apps.maps", "https://www.google.com/maps", "Открываю карты.")
                command.contains("браузер") || command.contains("интернет") ->
                    launch("com.android.chrome", "https://www.google.com", "Открываю браузер.")
                command.contains("камер") -> {
                    startActivity(Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "Открываю камеру."
                }
                command.contains("настройк") -> {
                    startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "Открываю настройки."
                }
                command.contains("музык") || command.contains("плеер") -> {
                    startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "Открываю музыкальное приложение."
                }
                command.contains("погода") -> {
                    openSearch(if (command.contains("завтра")) "погода завтра" else "погода сейчас")
                    "Ищу прогноз погоды."
                }
                command.startsWith("найди ") || command.startsWith("найти ") || command.startsWith("поиск ") || command.startsWith("ищи ") -> {
                    val query = command.substringAfter(' ').trim()
                    if (query.isBlank()) "Что именно найти?" else {
                        openSearch(query)
                        "Ищу: " + query
                    }
                }
                command.startsWith("позвони ") || command.startsWith("набери ") || command.startsWith("номер ") -> {
                    val number = command.substringAfter(' ').filter { it.isDigit() || it == '+' }
                    if (number.isBlank()) "Назови номер телефона."
                    else {
                        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        "Открываю набор номера. Проверь номер и подтверди звонок."
                    }
                }
                command.startsWith("сообщение ") || command.startsWith("смс ") -> {
                    val parts = command.split(" ", limit = 3)
                    if (parts.size < 3) "Скажи: сообщение, номер, текст."
                    else {
                        val number = parts[1].filter { it.isDigit() || it == '+' }
                        if (number.isBlank()) "Не распознал номер."
                        else {
                            startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + number))
                                .putExtra("sms_body", parts[2]).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            "Открываю сообщение. Проверь текст и отправь вручную."
                        }
                    }
                }
                command.startsWith("позвони ") || command.startsWith("набери ") || command.startsWith("номер ") -> {
                    val number = command.substringAfter(' ').filter { it.isDigit() || it == '+' }
                    if (number.isBlank()) "Назови номер телефона."
                    else {
                        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        "Открываю набор номера. Проверь номер и подтверди звонок."
                    }
                }
                command.startsWith("сообщение ") || command.startsWith("смс ") -> {
                    val parts = command.split(" ", limit = 3)
                    if (parts.size < 3) "Скажи: сообщение, номер, текст."
                    else {
                        val number = parts[1].filter { it.isDigit() || it == '+' }
                        if (number.isBlank()) "Не распознал номер."
                        else {
                            startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + number))
                                .putExtra("sms_body", parts[2]).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            "Открываю сообщение. Проверь текст и отправь вручную."
                        }
                    }
                }
                else -> {
                    openSearch(command)
                    "Не знаю эту команду напрямую. Ищу информацию в интернете."
                }
            }
        } catch (_: Exception) {
            "Не удалось выполнить команду. Проверь, установлено ли приложение."
        }
        respond(answer)
    }

    private fun launch(packageName: String, url: String, message: String): String {
        val app = packageManager.getLaunchIntentForPackage(packageName)
        val intent = (app ?: Intent(Intent.ACTION_VIEW, Uri.parse(url))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        return message
    }

    private fun goHome(message: String): String {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return message
    }

    private fun openSearch(query: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun respond(message: String) {
        updateNotification(message)
        if (tts != null) tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "quantum_reply")
        else stopSelf()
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
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.quantum.assistant.STOP_LISTENING"
        private const val CHANNEL_ID = "quantum_background_voice"
        private const val NOTIFICATION_ID = 2048
    }
}
