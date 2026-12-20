package com.quantum.assistant

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object QuantumAI {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private const val HISTORY_KEY = "conversation_history"
    private const val MAX_HISTORY_MESSAGES = 12

    fun ask(context: Context, prompt: String, callback: (String) -> Unit) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences("quantum", Context.MODE_PRIVATE)
        val apiKey = prefs.getString("openai_api_key", "").orEmpty().trim()
        if (apiKey.isBlank()) {
            mainHandler.post { callback("Чтобы отвечать на вопросы самостоятельно, добавь API-ключ OpenAI в настройках QUANTUM.") }
            return
        }

        executor.execute {
            var httpConnection: HttpURLConnection? = null
            val answer = try {
                val history = try {
                    JSONArray(prefs.getString(HISTORY_KEY, "[]").orEmpty())
                } catch (_: Exception) {
                    JSONArray()
                }

                val messages = JSONArray()
                    .put(JSONObject()
                        .put("role", "system")
                        .put("content", "Ты QUANTUM — голосовой AI-помощник на русском языке. Отвечай естественно, точно и понятно. Учитывай контекст предыдущих реплик. Если вопрос требует актуальных данных, честно сообщи, если у тебя нет доступа к поиску в интернете. Не утверждай, что выполнил действия на телефоне, если они не были выполнены. Для звонков, сообщений и других чувствительных действий требуй подтверждение пользователя."))

                val first = (history.length() - MAX_HISTORY_MESSAGES).coerceAtLeast(0)
                for (i in first until history.length()) {
                    val item = history.optJSONObject(i) ?: continue
                    val role = item.optString("role")
                    val text = item.optString("content")
                    if ((role == "user" || role == "assistant") && text.isNotBlank()) {
                        messages.put(JSONObject().put("role", role).put("content", text))
                    }
                }
                messages.put(JSONObject().put("role", "user").put("content", prompt))

                httpConnection = (URL("https://api.openai.com/v1/chat/completions").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 45000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $apiKey")
                    setRequestProperty("Content-Type", "application/json")
                }

                val body = JSONObject()
                    .put("model", "gpt-4o-mini")
                    .put("messages", messages)
                    .put("temperature", 0.5)

                httpConnection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = httpConnection.responseCode
                val stream = if (status in 200..299) httpConnection.inputStream else httpConnection.errorStream
                val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = JSONObject(responseText)

                if (status !in 200..299 || json.has("error")) {
                    val apiMessage = json.optJSONObject("error")?.optString("message").orEmpty()
                    when {
                        status == 401 -> "API-ключ не принят. Проверь ключ OpenAI."
                        status == 429 -> "Лимит API или баланс исчерпан. Проверь оплату и лимиты OpenAI."
                        status == 403 -> "Доступ к модели запрещён для этого API-аккаунта."
                        apiMessage.isNotBlank() -> "Ошибка AI-сервиса ($status): $apiMessage"
                        else -> "AI-сервис вернул ошибку $status. Попробуй позже."
                    }
                } else {
                    val reply = json.getJSONArray("choices").getJSONObject(0)
                        .getJSONObject("message").optString("content").trim()
                    if (reply.isBlank()) {
                        "Не получил текстовый ответ. Повтори запрос."
                    } else {
                        history.put(JSONObject().put("role", "user").put("content", prompt))
                        history.put(JSONObject().put("role", "assistant").put("content", reply))
                        val trimmed = JSONArray()
                        val keepFrom = (history.length() - MAX_HISTORY_MESSAGES).coerceAtLeast(0)
                        for (i in keepFrom until history.length()) trimmed.put(history.get(i))
                        prefs.edit().putString(HISTORY_KEY, trimmed.toString()).apply()
                        reply
                    }
                }
            } catch (e: Exception) {
                when (e) {
                    is java.net.UnknownHostException -> "Нет соединения с интернетом. Проверь сеть."
                    is java.net.SocketTimeoutException -> "AI-сервис долго не отвечает. Попробуй ещё раз."
                    else -> "Не удалось связаться с AI-сервисом. Проверь интернет и настройки API."
                }
            } finally {
                httpConnection?.disconnect()
            }
            mainHandler.post { callback(answer) }
        }
    }

    fun clearConversation(context: Context) {
        context.applicationContext.getSharedPreferences("quantum", Context.MODE_PRIVATE)
            .edit().remove(HISTORY_KEY).apply()
    }
}
