package com.quantum.assistant

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Date
import java.util.Locale

private val QuantumBlue = Color(0xFF63D6FF)
private val Panel = Color(0xFF172435)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var onRecognized: ((String) -> Unit)? = null
    private var requestBackgroundAfterPermission = false
    private val aiPrefs by lazy { getSharedPreferences("quantum_ai", MODE_PRIVATE) }
    private val aiHistory = mutableListOf<Pair<String, String>>()

    private fun saveAISettings(endpoint: String, accessKey: String) {
        aiPrefs.edit()
            .putString("endpoint", endpoint.trim().trimEnd('/'))
            .putString("access_key", accessKey.trim())
            .apply()
    }

    private fun askAI(question: String, callback: (String) -> Unit) {
        val endpoint = aiPrefs.getString("endpoint", "").orEmpty().trim().trimEnd('/')
        val accessKey = aiPrefs.getString("access_key", "").orEmpty().trim()
        if (endpoint.isBlank() || accessKey.isBlank()) {
            callback("ИИ ещё не подключён. Сначала укажи адрес сервера и ключ доступа в разделе «Подключение ИИ».")
            return
        }
        val messages = JSONArray()
        synchronized(aiHistory) {
            aiHistory.takeLast(12).forEach { item ->
                messages.put(JSONObject().put("role", item.first).put("content", item.second))
            }
        }
        messages.put(JSONObject().put("role", "user").put("content", question))
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL("$endpoint/chat").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 45000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Authorization", "Bearer $accessKey")
                }
                connection.outputStream.use { it.write(JSONObject().put("messages", messages).toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
                val payload = if (raw.isNotBlank()) JSONObject(raw) else JSONObject()
                val reply = if (code in 200..299) payload.optString("reply", "") else payload.optString("error", "Сервер ИИ вернул ошибку $code.")
                if (code in 200..299 && reply.isNotBlank()) {
                    synchronized(aiHistory) {
                        aiHistory.add("user" to question)
                        aiHistory.add("assistant" to reply)
                        while (aiHistory.size > 24) aiHistory.removeAt(0)
                    }
                }
                runOnUiThread { callback(reply.ifBlank { "Пустой ответ от ИИ. Попробуй ещё раз." }) }
            } catch (_: Exception) {
                runOnUiThread { callback("Не удалось связаться с сервером QUANTUM AI. Проверь интернет, адрес Worker и ключ доступа.") }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && requestBackgroundAfterPermission) {
            requestBackgroundAfterPermission = false
            startBackgroundService()
        } else if (granted) startRecognition()
        else onRecognized?.invoke("Для голосового ввода нужно разрешение на микрофон.")
    }

    private fun enableBackgroundListening() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestBackgroundAfterPermission = true
            permission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        startBackgroundService()
    }

    private fun startBackgroundService() {
        try {
            val serviceIntent = Intent(this, QuantumListeningService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ContextCompat.startForegroundService(this, serviceIntent)
            else startService(serviceIntent)
            speak("Фоновое прослушивание включено. Скажи: Квантум.")
        } catch (_: Exception) {
            speak("Не удалось запустить фоновое прослушивание. Проверь разрешение микрофона.")
        }
    }

    private val assistantRoleRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) speak("QUANTUM назначен помощником по умолчанию.")
        else speak("Назначение помощником не завершено.")
    }

    private fun requestAssistantRole() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            speak("На этой версии Android назначение помощника через системную роль недоступно.")
            return
        }
        val roleManager = getSystemService(RoleManager::class.java)
        if (!roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
            speak("Система не предоставляет роль цифрового помощника для этого устройства.")
        } else if (roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
            speak("QUANTUM уже выбран помощником по умолчанию.")
        } else {
            assistantRoleRequest.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        }
        setContent {
            QuantumScreen(
                ::listen, ::speak, ::handleCommand, ::requestAssistantRole,
                ::enableBackgroundListening, ::askAI, ::saveAISettings,
                aiPrefs.getString("endpoint", "").orEmpty(),
                aiPrefs.getString("access_key", "").orEmpty()
            )
        }
        if (intent?.action == Intent.ACTION_ASSIST) {
            window.decorView.post { listen { phrase -> speak(handleCommand(phrase)) } }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("ru", "RU"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.getDefault()
            }
        }
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "quantum_reply")
    }

    private fun listen(callback: (String) -> Unit) {
        onRecognized = callback
        if (speechRecognizer == null) {
            callback("На устройстве не найдена служба распознавания речи.")
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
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
            override fun onError(error: Int) {
                onRecognized?.invoke("Не удалось распознать речь. Попробуй ещё раз.")
            }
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
            putExtra(RecognizerIntent.EXTRA_PROMPT, "QUANTUM слушает")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        recognizer.startListening(intent)
    }

    private fun handleCommand(raw: String): String {
        val command = raw.lowercase(Locale("ru", "RU")).trim()
        return try {
            when {
                command in listOf("привет", "здравствуй", "доброе утро", "добрый день", "добрый вечер") ->
                    "Привет. Я QUANTUM. Чем могу помочь?"
                command.contains("помощь") || command == "что ты умеешь" ->
                    "Я умею открывать YouTube, браузер, карты, камеру, музыку и настройки, искать информацию и погоду, а также открывать набор номера и сообщения."
                command.contains("который час") || command == "время" ->
                    "Сейчас " + SimpleDateFormat("HH:mm", Locale("ru", "RU")).format(Date())
                command.contains("какое сегодня число") || command == "дата" ->
                    "Сегодня " + SimpleDateFormat("d MMMM yyyy года", Locale("ru", "RU")).format(Date())
                command.contains("закрой ютуб") || command.contains("закрыть ютуб") ||
                    command.contains("выйди из ютуб") || command.contains("сверни ютуб") ||
                    command.contains("закрой youtube") || command.contains("сверни youtube") ||
                    command.contains("закрой приложение") || command.contains("на главный экран") ->
                    goHome("Сворачиваю приложение и возвращаюсь на главный экран.")
                command.contains("youtube") || command.contains("ютуб") ->
                    launchPackage("com.google.android.youtube", "https://www.youtube.com", "Открываю YouTube.")
                command.contains("погода") -> {
                    val query = if (command.contains("завтра")) "погода завтра" else "погода сейчас"
                    openUrl("https://www.google.com/search?q=" + Uri.encode(query))
                    "Ищу прогноз погоды."
                }
                command.contains("настройки") -> {
                    startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
                    "Открываю настройки телефона."
                }
                command.contains("карты") || command.contains("маршрут") ->
                    launchPackage("com.google.android.apps.maps", "https://www.google.com/maps", "Открываю карты.")
                command.contains("камер") -> {
                    startActivity(Intent(MediaStore.ACTION_IMAGE_CAPTURE))
                    "Открываю камеру."
                }
                command.contains("музык") || command.contains("плеер") -> {
                    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
                    startActivity(intent)
                    "Открываю музыкальное приложение."
                }
                command.contains("браузер") || command.contains("интернет") ->
                    launchPackage("com.android.chrome", "https://www.google.com", "Открываю браузер.")
                command.contains("позвони") || command.startsWith("набери ") || command.startsWith("номер ") -> {
                    val number = command.substringAfter(" ", "").filter { it.isDigit() || it == '+' }
                    if (number.isBlank()) "Назови номер телефона после команды «Позвони»."
                    else {
                        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
                        "Открываю набор номера. Проверь номер и подтверди звонок."
                    }
                }
                command.startsWith("сообщение ") || command.startsWith("смс ") -> {
                    val parts = command.split(" ", limit = 3)
                    if (parts.size < 3) "Скажи: сообщение, номер, текст."
                    else {
                        val number = parts[1].filter { it.isDigit() || it == '+' }
                        if (number.isBlank()) "Не распознал номер телефона."
                        else {
                            startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).putExtra("sms_body", parts[2]))
                            "Открываю сообщения. Проверь текст и отправь вручную."
                        }
                    }
                }
                command.startsWith("найди ") || command.startsWith("найти ") || command.startsWith("поиск ") ||
                    command.startsWith("ищи ") -> {
                    val query = raw.substringAfter(" ").trim()
                    if (query.isBlank()) "Что именно найти?"
                    else {
                        openUrl("https://www.google.com/search?q=" + Uri.encode(query))
                        "Ищу в интернете: $query"
                    }
                }
                else -> {
                    openUrl("https://www.google.com/search?q=" + Uri.encode(raw))
                    "__ASK_AI__"
                }
            }
        } catch (_: Exception) {
            "Не удалось открыть нужное приложение. Возможно, оно не установлено."
        }
    }

    private fun launchPackage(packageName: String, fallbackUrl: String, message: String): String {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) startActivity(launch) else openUrl(fallbackUrl)
        return message
    }

    private fun goHome(message: String): String {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
        return message
    }

    private fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun QuantumScreen(
    listen: ((String) -> Unit) -> Unit,
    speak: (String) -> Unit,
    execute: (String) -> String,
    requestAssistant: () -> Unit,
    enableBackgroundListening: () -> Unit,
    askAI: (String, (String) -> Unit) -> Unit,
    saveAISettings: (String, String) -> Unit,
    initialEndpoint: String,
    initialAccessKey: String
) {
    var heard by remember { mutableStateOf("Нажми микрофон или введи команду.") }
    var response by remember { mutableStateOf("Я готов. Слушаю тебя.") }
    var listening by remember { mutableStateOf(false) }
    var typedCommand by remember { mutableStateOf("") }
    var aiEndpoint by remember { mutableStateOf(initialEndpoint) }
    var aiAccessKey by remember { mutableStateOf(initialAccessKey) }
    var aiBusy by remember { mutableStateOf(false) }

    fun runCommand(command: String) {
        if (command.isBlank()) return
        heard = command
        typedCommand = ""
        val localResponse = execute(command)
        if (localResponse == "__ASK_AI__") {
            response = "Думаю…"
            aiBusy = true
            askAI(command) { answer ->
                response = answer
                aiBusy = false
                speak(answer)
            }
        } else {
            response = localResponse
            speak(response)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = QuantumBlue,
        secondary = Color(0xFF9CB8D0),
        background = Color(0xFF09121D),
        surface = Panel
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(0xFF07111F), Color(0xFF0B1D31), Color(0xFF081321)))
                )
            ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.fillMaxWidth().background(
                        Brush.horizontalGradient(listOf(Color(0xFF10243A), Color(0xFF132F49), Color(0xFF10243A))),
                        RoundedCornerShape(22.dp)
                    ).padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Q", fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color(0xFFB8F4FF))
                        Text("QUANTUM", fontSize = 29.sp, fontWeight = FontWeight.ExtraBold, color = QuantumBlue, letterSpacing = 5.sp)
                        Text("PERSONAL AI  ·  v2.3.1", color = Color(0xFF9CB8D0), fontSize = 10.sp, letterSpacing = 2.sp)
                    }
                }
                Spacer(Modifier.height(24.dp))
                Box(
                    Modifier.size(190.dp).background(
                        Brush.radialGradient(listOf(Color(0xFF1C5574), Color(0xFF102B40), Color(0xFF0B1A2A))),
                        CircleShape
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = {
                            listening = true
                            listen { phrase ->
                                heard = phrase
                                listening = false
                                if (phrase.startsWith("Не удалось") || phrase.startsWith("Для голосового") || phrase.startsWith("На устройстве")) {
                                    response = phrase
                                } else {
                                    val localResponse = execute(phrase)
                                    if (localResponse == "__ASK_AI__") {
                                        response = "Думаю…"
                                        aiBusy = true
                                        askAI(phrase) { answer ->
                                            response = answer
                                            aiBusy = false
                                            speak(answer)
                                        }
                                    } else {
                                        response = localResponse
                                        speak(response)
                                    }
                                }
                            }
                        },
                        enabled = !listening,
                        modifier = Modifier.size(138.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = QuantumBlue, contentColor = Color(0xFF071522))
                    ) {
                        Text(if (listening) "СЛУШАЮ…" else "🎙", fontSize = if (listening) 16.sp else 42.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(if (listening) "ГОВОРИ СЕЙЧАС" else "НАЖМИ, ЧТОБЫ ГОВОРИТЬ", color = QuantumBlue, fontSize = 11.sp, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).background(if (listening) Color(0xFF54E6A5) else Color(0xFF5D7892), CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(if (listening) "ГОЛОСОВОЙ КАНАЛ АКТИВЕН" else "СИСТЕМА ГОТОВА", color = if (listening) Color(0xFF75E8B5) else Color(0xFF8FAAC1), fontSize = 10.sp, letterSpacing = 1.4.sp)
                }
                Spacer(Modifier.height(16.dp))
                InfoPanel("ТВОЯ КОМАНДА", heard)
                Spacer(Modifier.height(10.dp))
                InfoPanel("ОТВЕТ QUANTUM", response)
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(
                    value = typedCommand,
                    onValueChange = { typedCommand = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { Text("Напиши команду") },
                    trailingIcon = {
                        TextButton(onClick = { runCommand(typedCommand) }) { Text("ОТПРАВИТЬ") }
                    }
                )
                Spacer(Modifier.height(18.dp))
                Text("БЫСТРЫЕ КОМАНДЫ", color = Color(0xFF9CB8D0), fontSize = 11.sp, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickCommand("YouTube", Modifier.weight(1f)) { runCommand("Открой YouTube") }
                    QuickCommand("Погода", Modifier.weight(1f)) { runCommand("Погода завтра") }
                    QuickCommand("Карты", Modifier.weight(1f)) { runCommand("Открой карты") }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickCommand("Камера", Modifier.weight(1f)) { runCommand("Открой камеру") }
                    QuickCommand("Настройки", Modifier.weight(1f)) { runCommand("Открой настройки") }
                    QuickCommand("Помощь", Modifier.weight(1f)) { runCommand("Помощь") }
                }
                Spacer(Modifier.height(18.dp))
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Panel)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("ПОДКЛЮЧЕНИЕ ИИ", color = QuantumBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = aiEndpoint,
                            onValueChange = { aiEndpoint = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Адрес Cloudflare Worker") },
                            placeholder = { Text("https://quantum-ai....workers.dev") }
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = aiAccessKey,
                            onValueChange = { aiAccessKey = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Ключ доступа") },
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { saveAISettings(aiEndpoint, aiAccessKey); response = "Настройки ИИ сохранены."; speak(response) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = aiEndpoint.startsWith("https://") && aiAccessKey.isNotBlank(),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("СОХРАНИТЬ ПОДКЛЮЧЕНИЕ") }
                        Text(
                            if (aiBusy) "ИИ обрабатывает запрос…" else "Используется бесплатная модель. При исчерпании суточного лимита ответы возобновятся после сброса квоты.",
                            color = Color(0xFF71879B), fontSize = 10.sp
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(onClick = requestAssistant, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1C3B52))) {
                    Text("СДЕЛАТЬ QUANTUM ПОМОЩНИКОМ ПО УМОЛЧАНИЮ", fontSize = 11.sp, color = QuantumBlue)
                }
                Spacer(Modifier.height(10.dp))
                Button(onClick = enableBackgroundListening, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF164A3B))) {
                    Text("ВКЛЮЧИТЬ ФОНОВОЕ ПРОСЛУШИВАНИЕ", fontSize = 11.sp, color = Color.White)
                }
                Spacer(Modifier.height(8.dp))
                Text("QUANTUM будет слушать ключевую фразу с постоянным системным уведомлением. Остановить можно через уведомление. Android может ограничивать запуск приложений из фона.", color = Color(0xFF71879B), fontSize = 11.sp)
                Spacer(Modifier.height(22.dp))
                Text("Звонки и SMS требуют подтверждения на телефоне.", color = Color(0xFF71879B), fontSize = 11.sp)
            }
            }
        }
    }
}

@Composable
private fun InfoPanel(title: String, value: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = QuantumBlue, fontSize = 10.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(value, color = Color.White, fontSize = 15.sp)
        }
    }
}

@Composable
private fun QuickCommand(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier.height(44.dp), shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
        Text(label, fontSize = 11.sp, maxLines = 1)
    }
}
