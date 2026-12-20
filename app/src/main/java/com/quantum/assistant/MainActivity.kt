package com.quantum.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.tts.TextToSpeech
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var onRecognized: ((String) -> Unit)? = null
    private var pendingMicAction: (() -> Unit)? = null

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val action = pendingMicAction
            pendingMicAction = null
            action?.invoke() ?: startRecognition()
        } else {
            pendingMicAction = null
            onRecognized?.invoke("Нужно разрешение на микрофон.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        if (SpeechRecognizer.isRecognitionAvailable(this)) speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        setContent {
            QuantumScreen(
                listen = ::listen,
                speak = ::speak,
                execute = ::handleCommand,
                startAlwaysOn = ::startWakeService,
                stopAlwaysOn = ::stopWakeService,
                initialApiKey = loadApiKey(),
                saveApiKey = ::saveApiKey
            )
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale("ru", "RU")
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "quantum_reply")
    }

    private fun listen(callback: (String) -> Unit) {
        onRecognized = callback
        if (speechRecognizer == null) { callback("На устройстве нет службы распознавания речи."); return }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingMicAction = { startRecognition() }
            permission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        startRecognition()
    }

    private fun startRecognition() {
        val recognizer = speechRecognizer ?: return
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) { onRecognized?.invoke("Не удалось распознать речь. Попробуй ещё раз.") }
            override fun onResults(results: Bundle?) {
                val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                onRecognized?.invoke(phrase ?: "Не расслышал команду.")
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Слушаю команду QUANTUM")
        }
        recognizer.startListening(intent)
    }

    private fun startWakeService() {
        val start: () -> Unit = {
            ContextCompat.startForegroundService(this, Intent(this, WakeWordService::class.java))
            Unit
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingMicAction = start
            permission.launch(Manifest.permission.RECORD_AUDIO)
        } else start()
    }

    private fun stopWakeService() {
        stopService(Intent(this, WakeWordService::class.java))
    }

    private fun loadApiKey(): String =
        getSharedPreferences("quantum", MODE_PRIVATE).getString("openai_api_key", "").orEmpty()

    private fun saveApiKey(key: String) {
        getSharedPreferences("quantum", MODE_PRIVATE).edit().putString("openai_api_key", key.trim()).apply()
    }

    private fun handleCommand(raw: String): String {
        val command = raw.lowercase(Locale("ru", "RU")).trim()
        return try {
            when {
                command.contains("youtube") || command.contains("ютуб") -> {
                    openUrl("https://www.youtube.com"); "Открываю YouTube."
                }
                command.contains("погода") -> {
                    openUrl("https://www.google.com/search?q=" + Uri.encode("погода завтра")); "Ищу прогноз погоды."
                }
                command.contains("настройки") -> {
                    startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)); "Открываю настройки."
                }
                command.startsWith("найди ") || command.startsWith("найти ") || command.startsWith("поиск ") -> {
                    val q = command.removePrefix("найди ").removePrefix("найти ").removePrefix("поиск ")
                    openUrl("https://www.google.com/search?q=" + Uri.encode(q)); "Ищу: $q"
                }
                command.startsWith("позвони ") || command.startsWith("набери ") -> {
                    val number = command.substringAfter(" ").filter { it.isDigit() || it == '+' }
                    if (number.isBlank()) "Назови номер телефона." else {
                        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
                        "Открываю набор номера. Подтверди звонок на телефоне."
                    }
                }
                command.startsWith("сообщение ") || command.startsWith("смс ") -> {
                    val parts = command.split(" ", limit = 3)
                    if (parts.size < 3) "Скажи: сообщение, номер, текст." else {
                        val number = parts[1].filter { it.isDigit() || it == '+' }
                        startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).putExtra("sms_body", parts[2]))
                        "Открываю сообщения. Проверь текст и отправь вручную."
                    }
                }
                else -> {
                    openUrl("https://www.google.com/search?q=" + Uri.encode(raw))
                    "Пока не умею выполнять эту команду напрямую. Ищу информацию в интернете."
                }
            }
        } catch (_: Exception) {
            "Не удалось выполнить команду. Проверь доступность нужного приложения."
        }
    }

    private fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun QuantumScreen(
    listen: ((String) -> Unit) -> Unit,
    speak: (String) -> Unit,
    execute: (String) -> String,
    startAlwaysOn: () -> Unit,
    stopAlwaysOn: () -> Unit,
    initialApiKey: String,
    saveApiKey: (String) -> Unit
) {
    var heard by remember { mutableStateOf("Нажми кнопку и произнеси команду.") }
    var response by remember { mutableStateOf("Я готов к работе.") }
    var listening by remember { mutableStateOf(false) }
    var apiKey by remember { mutableStateOf(initialApiKey) }
    var alwaysOn by remember { mutableStateOf(false) }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("QUANTUM", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
                Text("AI-помощник · 2.0", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(24.dp))
                Button(onClick = {
                    if (alwaysOn) {
                        stopAlwaysOn()
                        alwaysOn = false
                    } else {
                        startAlwaysOn()
                        alwaysOn = true
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (alwaysOn) "ОТКЛЮЧИТЬ АКТИВАЦИЮ" else "ВКЛЮЧИТЬ «КВАНТУМ»")
                }
                Text(
                    if (alwaysOn) "Фоновая активация включена. Скажи: «Квантум»." else "Для активации в фоне включи режим ожидания.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("OpenAI API-ключ") },
                    placeholder = { Text("sk-…") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(onClick = { saveApiKey(apiKey); response = "API-ключ сохранён на устройстве." }) {
                    Text("СОХРАНИТЬ КЛЮЧ")
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = {
                        listening = true
                        listen { phrase ->
                            heard = phrase
                            listening = false
                            response = if (phrase.startsWith("Не ") || phrase.startsWith("Нужно ")) phrase else execute(phrase)
                            speak(response)
                        }
                    },
                    enabled = !listening,
                    modifier = Modifier.size(160.dp)
                ) {
                    Text(if (listening) "СЛУШАЮ…" else "ГОВОРИТЬ", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(24.dp))
                Text("Распознано", style = MaterialTheme.typography.titleMedium)
                Text(heard, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                Text("QUANTUM", style = MaterialTheme.typography.titleMedium)
                Text(response, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(20.dp))
                Text(
                    "Важно: фоновое распознавание требует постоянной системной службы и уведомления. Android показывает системный индикатор использования микрофона. Для AI-ответов нужен отдельный API-ключ; подписка ChatGPT его не включает.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
