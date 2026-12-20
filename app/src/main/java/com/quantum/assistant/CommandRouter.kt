package com.quantum.assistant

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import java.util.Locale

/**
 * Shared command dispatcher used by both tap-to-speak and wake-word modes.
 * Sensitive actions (calls and SMS) open the system UI and require user confirmation.
 */
object CommandRouter {
    fun execute(context: Context, raw: String, callback: (String) -> Unit) {
        val command = raw.lowercase(Locale("ru", "RU")).trim()
        val launchFlags = Intent.FLAG_ACTIVITY_NEW_TASK
        try {
            when {
                command.contains("youtube") || command.contains("ютуб") -> {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com")).addFlags(launchFlags))
                    callback("Открываю YouTube.")
                }
                command.contains("настройки") -> {
                    context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(launchFlags))
                    callback("Открываю настройки.")
                }
                command.startsWith("позвони ") || command.startsWith("набери ") -> {
                    val number = command.substringAfter(" ").filter { it.isDigit() || it == '+' }
                    if (number.isBlank()) callback("Назови номер телефона.") else {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).addFlags(launchFlags))
                        callback("Открываю набор номера. Подтверди звонок на телефоне.")
                    }
                }
                command.startsWith("сообщение ") || command.startsWith("смс ") -> {
                    val parts = command.split(" ", limit = 3)
                    if (parts.size < 3) callback("Скажи: сообщение, номер, текст.") else {
                        val number = parts[1].filter { it.isDigit() || it == '+' }
                        if (number.isBlank()) callback("Не распознал номер телефона.") else {
                            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number"))
                                .putExtra("sms_body", parts[2]).addFlags(launchFlags))
                            callback("Открываю сообщения. Проверь текст и отправь вручную.")
                        }
                    }
                }
                else -> QuantumAI.ask(context, raw, callback)
            }
        } catch (_: Exception) {
            callback("Не удалось выполнить действие. Проверь доступность нужного приложения.")
        }
    }
}
