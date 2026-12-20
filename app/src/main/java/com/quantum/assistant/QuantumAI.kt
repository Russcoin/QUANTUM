package com.quantum.assistant

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object QuantumAI {
    private val executor = Executors.newSingleThreadExecutor()

    fun ask(context: Context, prompt: String, callback: (String) -> Unit) {
        val prefs = context.getSharedPreferences("quantum", Context.MODE_PRIVATE)
        val apiKey = prefs.getString("openai_api_key", "").orEmpty().trim()
        if (apiKey.isBlank()) {
            callback("Чтобы отвечать на вопросы самостоятельно, добавь API-ключ OpenAI в настройках QUANTUM.")
            return
        }
        executor.execute {
            val answer = try {
                val connection = (URL("https://api.openai.com/v1/chat/completions").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 30000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $apiKey")
                    setRequestProperty("Content-Type", "application/json")
                }
                val body = JSONObject()
                    .put("model", "gpt-4o-mini")
                    .put("messages", JSONArray()
                        .put(JSONObject().put("role", "system").put("content",
                            "Ты QUANTUM, полезный голосовой помощник на русском языке. Отвечай прямо, понятно и кратко. Если не знаешь — скажи об этом. Не утверждай, что выполнил действия на телефоне, если не выполнил."))
                        .put(JSONObject().put("role", "user").put("content", prompt)))
                    .put("temperature", 0.5)
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
                val response = stream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val json = JSONObject(response)
                if (json.has("error")) json.getJSONObject("error").optString("message", "Ошибка AI-сервиса.")
                else json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content", "Не получил ответ.")
            } catch (e: Exception) {
                "Не удалось получить ответ от AI. Проверь интернет и API-ключ."
            }
            android.os.Handler(context.mainLooper).post { callback(answer) }
        }
    }
}
