package com.buildalot.app

import android.content.Context
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

/** Загрузка оригинальных ресурсов из assets (извлечены tools/extract_assets.py). */
object Assets {
    private val cache = HashMap<String, ImageBitmap?>()
    lateinit var strings: List<String>
    fun init(ctx: Context) {
        val arr = JSONArray(ctx.assets.open("data/strings.json").bufferedReader().readText())
        strings = List(arr.length()) { arr.getString(it) }
        app = ctx.applicationContext
    }
    private lateinit var app: Context
    /** id вида 0x3d4 -> images/r_3d4_0.png */
    fun img(id: Int, frame: Int = 0): ImageBitmap? = cache.getOrPut("$id/$frame") {
        runCatching {
            app.assets.open("images/r_${Integer.toHexString(id)}_$frame.png").use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
        }.getOrNull()
    }
    fun s(i: Int): String = strings.getOrElse(i) { "" }
    fun fmt(i: Int, vararg a: Any): String {
        var t = s(i); a.forEach { v -> val p = t.indexOfAny(charArrayOf('%')); if (p >= 0 && p + 1 < t.length) t = t.substring(0, p) + v + t.substring(p + 2) }
        return t
    }
}

private val Context.store by preferencesDataStore("buildalot")

class Settings(private val ctx: Context) {
    private val kDone = intPreferencesKey("career_done")
    private val kCasual = intPreferencesKey("casual_done")
    private val kSound = booleanPreferencesKey("sound")
    private val kVib = booleanPreferencesKey("vibration")
    val careerDone: Flow<Int> = ctx.store.data.map { it[kDone] ?: 0 }
    val casualDone: Flow<Int> = ctx.store.data.map { it[kCasual] ?: 0 }
    val sound: Flow<Boolean> = ctx.store.data.map { it[kSound] ?: true }
    val vibration: Flow<Boolean> = ctx.store.data.map { it[kVib] ?: true }
    suspend fun setCareerDone(v: Int) = ctx.store.edit { if (v > (it[kDone] ?: 0)) it[kDone] = v }
    suspend fun setCasualDone(v: Int) = ctx.store.edit { if (v > (it[kCasual] ?: 0)) it[kCasual] = v }
    suspend fun setSound(v: Boolean) = ctx.store.edit { it[kSound] = v }
    suspend fun setVibration(v: Boolean) = ctx.store.edit { it[kVib] = v }
    suspend fun clear() = ctx.store.edit { it.clear() }
}

object Sfx { const val CLICK = 0x138; const val MONEY = 0x139; const val ALERT = 0x13a; const val BUILD = 0x13b; const val ERROR = 0x13c; const val WIN = 0x136; const val LOSE = 0x13d }

class Audio(private val ctx: Context) {
    var soundOn = true; var vibrationOn = true
    private var player: MediaPlayer? = null
    private val pool = SoundPool.Builder().setMaxStreams(4)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val ids = HashMap<Int, Int>()
    init { listOf(Sfx.CLICK, Sfx.MONEY, Sfx.ALERT, Sfx.BUILD, Sfx.ERROR, Sfx.WIN, Sfx.LOSE).forEach { id ->
        runCatching { ctx.assets.openFd("audio/r_${Integer.toHexString(id)}.mp3").use { ids[id] = pool.load(it, 1) } } } }

    fun music(id: Int) {
        stopMusic(); if (!soundOn) return
        runCatching {
            val fd = ctx.assets.openFd("audio/r_${Integer.toHexString(id)}.mp3")
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(fd.fileDescriptor, fd.startOffset, fd.length); fd.close(); isLooping = true; setVolume(0.6f, 0.6f); prepare(); start()
            }
        }
    }
    fun pause() { runCatching { player?.pause() } }
    fun resume() { if (soundOn) runCatching { player?.start() } }
    fun stopMusic() { runCatching { player?.release() }; player = null }
    fun play(id: Int) { if (soundOn) ids[id]?.let { pool.play(it, 1f, 1f, 1, 0, 1f) } }
    fun vibrate(ms: Long = 30) {
        if (!vibrationOn) return
        val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            else @Suppress("DEPRECATION") ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        v?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }
    fun release() { stopMusic(); pool.release() }
}
