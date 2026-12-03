package com.buildalot.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.buildalot.core.CAREER
import com.buildalot.core.CASUAL
import com.buildalot.core.Level
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Splash : Screen; data object Menu : Screen; data object Career : Screen; data object Casual : Screen
    data object Settings : Screen; data object Help : Screen; data object About : Screen
    data class Play(val level: Level) : Screen
}

class MainActivity : ComponentActivity() {
    private lateinit var audio: Audio
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Assets.init(this)
        audio = Audio(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {          // иммерсивный режим
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        val settings = Settings(this)
        setContent {
            val scope = rememberCoroutineScope()
            var screen by remember { mutableStateOf<Screen>(Screen.Splash) }
            val done by settings.careerDone.collectAsState(initial = 0)
            val casualDone by settings.casualDone.collectAsState(initial = 0)
            val sound by settings.sound.collectAsState(initial = true)
            val vib by settings.vibration.collectAsState(initial = true)
            LaunchedEffect(sound, vib) { audio.soundOn = sound; audio.vibrationOn = vib; if (!sound) audio.stopMusic() }
            LaunchedEffect(screen is Screen.Play) { if (screen !is Screen.Play && sound) audio.music(0x12c) }
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                when (val s = screen) {
                    Screen.Splash -> SplashScreen { screen = Screen.Menu }
                    Screen.Menu -> { BackHandler { finish() }; MenuScreen(done, { screen = it }, { finish() }) }
                    Screen.Career -> { BackHandler { screen = Screen.Menu }
                        CareerScreen(done, { screen = Screen.Menu }) { screen = Screen.Play(CAREER[it]) } }
                    Screen.Casual -> { BackHandler { screen = Screen.Menu }
                        CasualScreen(casualDone, { screen = Screen.Menu }) { screen = Screen.Play(CASUAL[it]) } }
                    Screen.Settings -> { BackHandler { screen = Screen.Menu }
                        SettingsScreen(sound, vib, { scope.launch { settings.setSound(it) } }, { scope.launch { settings.setVibration(it) } },
                            { scope.launch { settings.clear() } }) { screen = Screen.Menu } }
                    Screen.Help -> { BackHandler { screen = Screen.Menu }; TextScreen(Assets.s(381), Assets.s(70)) { screen = Screen.Menu } }
                    Screen.About -> { BackHandler { screen = Screen.Menu }
                        TextScreen(Assets.s(54), "Застройщик\nВерсия " + Assets.s(30) + Assets.s(74) + Assets.s(75).replace("\$Name:  \$", "")) { screen = Screen.Menu } }
                    is Screen.Play -> GameScreen(s.level, audio,
                        onWin = { scope.launch { if (s.level.casual) settings.setCasualDone(s.level.index - 100 + 1) else settings.setCareerDone(s.level.index + 1) } },
                        onNext = {
                            val nextIdx = if (s.level.casual) -1 else s.level.index + 1
                            screen = if (nextIdx in CAREER.indices) Screen.Play(CAREER[nextIdx]) else if (s.level.casual) Screen.Casual else Screen.Career
                        },
                        onQuit = { screen = if (s.level.casual) Screen.Casual else Screen.Career })
                }
            }
        }
    }
    override fun onPause() { super.onPause(); audio.pause() }
    override fun onResume() { super.onResume(); audio.resume() }
    override fun onDestroy() { super.onDestroy(); audio.release() }
}
