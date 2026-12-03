package com.buildalot.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buildalot.core.*
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onDone: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { delay(1600); step = 1; delay(1600); onDone() }
    Box(Modifier.fillMaxSize().background(Color.Black).clickable { onDone() }, Alignment.Center) {
        // 0x463 = логотип Glu, 0x1 = HipSoft (оригинальная последовательность)
        Sprite(if (step == 0) 0x463 else 0x1, Modifier.height(180.dp))
    }
}

@Composable
fun MenuScreen(careerDone: Int, go: (Screen) -> Unit, exit: () -> Unit) {
    var lockedMsg by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Grass)) {
        Assets.img(0x45e)?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.None) }
        Row(Modifier.fillMaxSize().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GText("Застройщик", 40.sp, Gold, align = TextAlign.Center)
                GButton(Assets.s(377), Modifier.width(220.dp)) { go(Screen.Career) }
                GButton(Assets.s(378), Modifier.width(220.dp)) { if (careerDone >= 3) go(Screen.Casual) else lockedMsg = true }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton(Assets.s(379), Modifier.width(106.dp)) { go(Screen.Settings) }
                    GButton(Assets.s(381), Modifier.width(106.dp)) { go(Screen.Help) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton(Assets.s(380), Modifier.width(106.dp)) { go(Screen.About) }
                    GButton(Assets.s(384), Modifier.width(106.dp)) { exit() }
                }
            }
        }
        if (lockedMsg) Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable { lockedMsg = false }, Alignment.Center) {
            WoodPanel(Modifier.widthIn(max = 380.dp)) { GText(Assets.s(210), 16.sp, align = TextAlign.Center); Spacer(Modifier.height(10.dp)); GButton(Assets.s(6)) { lockedMsg = false } }
        }
    }
}

@Composable
fun ScreenFrame(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Brush2).safePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GButton(Assets.s(7), onClick = onBack); Spacer(Modifier.width(12.dp)); GText(title, 24.sp)
        }
        Spacer(Modifier.height(8.dp)); content()
    }
}
private val Brush2 = Color(0xFF2B4A2A)
@Composable
private fun Modifier.safePadding(): Modifier = this.windowInsetsPadding(WindowInsets.displayCutout).padding(12.dp)

@Composable
fun CareerScreen(done: Int, onBack: () -> Unit, play: (Int) -> Unit) {
    var town by remember { mutableIntStateOf(-1) }
    ScreenFrame(Assets.s(209), { if (town >= 0) town = -1 else onBack() }) {
        if (town < 0) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                items((0 until 8).toList()) { t ->
                    val first = Texts.TOWN_LEVELS.take(t).sum()
                    val locked = first > done
                    Column(Modifier.clickable(enabled = !locked) { town = t }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Sprite(Texts.TOWN_CARDS[t], Modifier.height(170.dp), alpha = if (locked) 0.35f else 1f)
                        GText(Assets.s(Texts.TOWNS[t]), 16.sp); if (locked) GText(Assets.s(373), 13.sp, Color.LightGray)
                    }
                }
            }
        } else {
            val first = Texts.TOWN_LEVELS.take(town).sum()
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Sprite(Texts.TOWN_CARDS[town], Modifier.height(190.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GText(Assets.s(Texts.TOWNS[town]), 20.sp, Gold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (k in 0 until Texts.TOWN_LEVELS[town]) {
                            val idx = first + k
                            GButton("${k + 1}", enabled = idx <= done) { play(idx) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CasualScreen(done: Int, onBack: () -> Unit, play: (Int) -> Unit) {
    ScreenFrame(Assets.s(211), onBack) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items((0 until 6).toList()) { i ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Sprite(Texts.TOWN_CARDS[i], Modifier.height(130.dp), alpha = if (i > done) 0.35f else 1f)
                    GText(Assets.s(Texts.TOWNS[i]), 14.sp)
                    GText(Assets.fmt(212, money(CASUAL[i].casualGoal)), 12.sp, Gold)
                    GButton("▶", enabled = i <= done) { play(i) }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(sound: Boolean, vib: Boolean, setSound: (Boolean) -> Unit, setVib: (Boolean) -> Unit, clear: () -> Unit, onBack: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    var cleared by remember { mutableStateOf(false) }
    ScreenFrame(Assets.s(57), onBack) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GButton(Assets.s(if (sound) 58 else 59), Modifier.width(260.dp)) { setSound(!sound) }
            GButton(Assets.s(if (vib) 60 else 61), Modifier.width(260.dp)) { setVib(!vib) }
            GButton(Assets.s(382), Modifier.width(260.dp)) { confirm = true }
            if (cleared) GText(Assets.s(386), 14.sp, Gold)
        }
        if (confirm) Box(Modifier.fillMaxSize().background(Color(0xAA000000)), Alignment.Center) {
            WoodPanel { GText(Assets.s(383), 18.sp); Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GButton(Assets.s(3)) { clear(); cleared = true; confirm = false }; GButton(Assets.s(4)) { confirm = false } } }
        }
    }
}

@Composable
fun TextScreen(title: String, body: String, onBack: () -> Unit) {
    ScreenFrame(title, onBack) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).widthIn(max = 620.dp)) { GText(body, 15.sp, bold = false) }
    }
}
