package com.quantum.assistant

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val QAccent = Color(0xFF55D9FF)
private val QBackground = Color(0xFF071321)
private val QSurface = Color(0xFF102338)
private val QMuted = Color(0xFF91A9BC)

@Composable
fun QuantumHomeScreen(
    listen: ((String) -> Unit) -> Unit,
    speak: (String) -> Unit,
    execute: (String) -> String,
    requestAssistant: () -> Unit,
    enableBackgroundListening: () -> Unit
) {
    var heard by remember { mutableStateOf("Здесь появится твоя команда") }
    var response by remember { mutableStateOf("Я готов к работе. Скажи, что нужно сделать.") }
    var listening by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }

    fun runCommand(command: String) {
        if (command.isBlank()) return
        heard = command
        response = execute(command)
        speak(response)
        typed = ""
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = QAccent, secondary = QMuted, background = QBackground,
        surface = QSurface, onSurface = Color.White
    )) {
        Surface(Modifier.fillMaxSize(), color = QBackground) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).background(QSurface, CircleShape), contentAlignment = Alignment.Center) {
                        Text("✦", color = QAccent, fontSize = 26.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("QUANTUM", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.5.sp)
                        Text("PERSONAL AI", color = QMuted, fontSize = 10.sp, letterSpacing = 2.sp)
                    }
                    Surface(color = Color(0xFF123A35), shape = RoundedCornerShape(30.dp)) {
                        Text("● READY", Modifier.padding(horizontal = 11.dp, vertical = 7.dp), color = Color(0xFF6CE3B0), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(34.dp))
                Text("ЧЕМ МОГУ ПОМОЧЬ?", color = QMuted, fontSize = 12.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(20.dp))
                Box(Modifier.size(208.dp).background(Color(0xFF0D263B), CircleShape), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(178.dp).background(Color(0xFF12344D), CircleShape), contentAlignment = Alignment.Center) {
                        Button(
                            onClick = {
                                listening = true
                                listen { phrase ->
                                    listening = false
                                    heard = phrase
                                    response = if (phrase.startsWith("Не удалось") || phrase.startsWith("Для голосового") || phrase.startsWith("На устройстве")) phrase else execute(phrase)
                                    speak(response)
                                }
                            },
                            enabled = !listening,
                            modifier = Modifier.size(138.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = QAccent, contentColor = QBackground)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (listening) "•••" else "◉", fontSize = 38.sp, fontWeight = FontWeight.Bold)
                                Text(if (listening) "СЛУШАЮ" else "ГОВОРИТЬ", fontSize = 10.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(if (listening) "Говори — я слушаю" else "Нажми, чтобы дать голосовую команду", color = QAccent, fontSize = 12.sp)
                Spacer(Modifier.height(26.dp))

                QInfoCard("ТВОЯ КОМАНДА", heard)
                Spacer(Modifier.height(10.dp))
                QInfoCard("ОТВЕТ QUANTUM", response)

                Spacer(Modifier.height(22.dp))
                Text("БЫСТРЫЙ ДОСТУП", Modifier.fillMaxWidth(), color = QMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    QAction("▶", "YouTube", Modifier.weight(1f)) { runCommand("Открой YouTube") }
                    QAction("☼", "Погода", Modifier.weight(1f)) { runCommand("Погода завтра") }
                    QAction("⌖", "Карты", Modifier.weight(1f)) { runCommand("Открой карты") }
                }
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    QAction("▣", "Камера", Modifier.weight(1f)) { runCommand("Открой камеру") }
                    QAction("⚙", "Настройки", Modifier.weight(1f)) { runCommand("Открой настройки") }
                    QAction("?", "Помощь", Modifier.weight(1f)) { runCommand("Помощь") }
                }

                Spacer(Modifier.height(22.dp))
                OutlinedTextField(
                    value = typed, onValueChange = { typed = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Напиши команду…", color = QMuted) },
                    singleLine = true, shape = RoundedCornerShape(16.dp),
                    trailingIcon = {
                        TextButton(onClick = { runCommand(typed) }) { Text("ОТПРАВИТЬ", color = QAccent, fontSize = 10.sp) }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = QAccent, unfocusedBorderColor = Color(0xFF29445A),
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White
                    )
                )

                Spacer(Modifier.height(22.dp))
                Text("ГОЛОСОВОЕ УПРАВЛЕНИЕ", Modifier.fillMaxWidth(), color = QMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = requestAssistant,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF17344B))
                ) { Text("НАЗНАЧИТЬ ПОМОЩНИКОМ ПО УМОЛЧАНИЮ", fontSize = 10.sp, color = QAccent, textAlign = TextAlign.Center) }
                Spacer(Modifier.height(9.dp))
                Button(
                    onClick = enableBackgroundListening,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF123A35))
                ) { Text("ВКЛЮЧИТЬ ФОНОВОЕ ПРОСЛУШИВАНИЕ", fontSize = 10.sp, color = Color(0xFF8DE8C1), textAlign = TextAlign.Center) }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Фоновый режим работает с постоянным системным уведомлением. Android может ограничивать запуск приложений из фона. Звонки и SMS требуют подтверждения.",
                    Modifier.fillMaxWidth(), color = Color(0xFF6F879A), fontSize = 11.sp, lineHeight = 16.sp, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun QInfoCard(title: String, value: String) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = QSurface)
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(title, color = QAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Spacer(Modifier.height(7.dp))
            Text(value, color = Color.White, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun QAction(symbol: String, title: String, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, modifier = modifier.height(70.dp),
        shape = RoundedCornerShape(15.dp),
        contentPadding = PaddingValues(4.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(symbol, color = QAccent, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Text(title, fontSize = 10.sp, maxLines = 1)
        }
    }
}