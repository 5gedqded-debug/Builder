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
import com.buildalot.core.PC_LEVELS
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Splash : Screen; data object Menu : Screen; data object Career : Screen; data object Settings : Screen
    data class Play(val index: Int) : Screen
}

class MainActivity : ComponentActivity() {
    private lateinit var audio: Audio
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Pic.init(this)
        audio = Audio(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        val settings = Settings(this)
        setContent {
            val scope = rememberCoroutineScope()
            var screen by remember { mutableStateOf<Screen>(Screen.Splash) }
            val done by settings.careerDone.collectAsState(initial = 0)
            val sound by settings.sound.collectAsState(initial = true)
            val vib by settings.vibration.collectAsState(initial = true)
            LaunchedEffect(sound, vib) { audio.soundOn = sound; audio.vibrationOn = vib; if (!sound) audio.stopMusic() }
            LaunchedEffect(screen is Screen.Play) { if (screen !is Screen.Play && sound) audio.music("globe") }
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                when (val s = screen) {
                    Screen.Splash -> SplashScreen { screen = Screen.Menu }
                    Screen.Menu -> { BackHandler { finish() }; MenuScreen(done, { screen = Screen.Career }, { screen = Screen.Settings }, { finish() }) }
                    Screen.Career -> { BackHandler { screen = Screen.Menu }
                        CareerScreen(done, { screen = Screen.Menu }) { screen = Screen.Play(it) } }
                    Screen.Settings -> { BackHandler { screen = Screen.Menu }
                        SettingsScreen(sound, vib, { scope.launch { settings.setSound(it) } }, { scope.launch { settings.setVibration(it) } },
                            { scope.launch { settings.clear() } }) { screen = Screen.Menu } }
                    is Screen.Play -> GameScreen(PC_LEVELS[s.index], audio,
                        onWin = { scope.launch { settings.setCareerDone(s.index + 1) } },
                        onNext = { screen = if (s.index + 1 in PC_LEVELS.indices) Screen.Play(s.index + 1) else Screen.Career },
                        onQuit = { screen = Screen.Career })
                }
            }
        }
    }
    override fun onPause() { super.onPause(); audio.pause() }
    override fun onResume() { super.onResume(); audio.resume() }
    override fun onDestroy() { super.onDestroy(); audio.release() }
}
