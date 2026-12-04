package com.buildalot.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buildalot.core.PC_LEVELS
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onDone: () -> Unit) {
    LaunchedEffect(Unit) { delay(1200); onDone() }
    Box(Modifier.fillMaxSize().background(Color.Black).clickable { onDone() }, contentAlignment = Alignment.Center) {
        Img("title/images/logo/frame01", Modifier.fillMaxWidth(0.7f))
    }
}

@Composable
fun MenuScreen(done: Int, onCareer: () -> Unit, onSettings: () -> Unit, onExit: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Img("title/images/screens/title01-sm", Modifier.fillMaxSize(), ContentScale.Crop)
        Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Img("title/images/logo/frame01", Modifier.fillMaxWidth(0.45f))
            Spacer(Modifier.height(12.dp))
            GButton(if (done > 0) "Продолжить карьеру" else "Играть", Modifier.width(260.dp)) { onCareer() }
            Spacer(Modifier.height(8.dp))
            GButton("Настройки", Modifier.width(260.dp)) { onSettings() }
            Spacer(Modifier.height(8.dp))
            GButton("Выход", Modifier.width(260.dp)) { onExit() }
        }
    }
}

@Composable
fun CareerScreen(done: Int, onBack: () -> Unit, onPlay: (Int) -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Img("globe/images/screens/map01", Modifier.fillMaxSize(), ContentScale.Crop, 0.45f)
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GButton("Назад") { onBack() }
                Spacer(Modifier.width(12.dp)); GText("Карьера: уровни", 22.sp, Gold)
            }
            Spacer(Modifier.height(8.dp))
            LazyVerticalGrid(GridCells.Adaptive(150.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PC_LEVELS) { l ->
                    val open = l.n <= done + 1
                    WoodPanel(Modifier.clickable(enabled = open) { onPlay(l.n - 1) }.then(if (open) Modifier else Modifier.background(Color(0x88000000)))) {
                        GText("Уровень ${l.n}" + if (l.n <= done) " ✔" else "", 16.sp, if (open) Gold else Color.Gray)
                        GText(l.town, 12.sp, bold = false)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(sound: Boolean, vib: Boolean, onSound: (Boolean) -> Unit, onVib: (Boolean) -> Unit, onReset: () -> Unit, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Img("title/images/screens/title01-sm", Modifier.fillMaxSize(), ContentScale.Crop, 0.4f)
        WoodPanel(Modifier.width(340.dp).verticalScroll(rememberScrollState())) {
            GText("Настройки", 22.sp, Gold)
            Spacer(Modifier.height(10.dp))
            GButton("Звук: " + if (sound) "вкл" else "выкл", Modifier.fillMaxWidth()) { onSound(!sound) }
            Spacer(Modifier.height(6.dp))
            GButton("Вибрация: " + if (vib) "вкл" else "выкл", Modifier.fillMaxWidth()) { onVib(!vib) }
            Spacer(Modifier.height(6.dp))
            GButton("Сбросить прогресс", Modifier.fillMaxWidth()) { onReset() }
            Spacer(Modifier.height(6.dp))
            GButton("Назад", Modifier.fillMaxWidth()) { onBack() }
        }
    }
}
