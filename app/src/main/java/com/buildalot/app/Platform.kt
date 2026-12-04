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
import org.json.JSONObject

/** Картинки PC-версии: assets/pc/<путь>.webp (пути в нижнем регистре, как в tools/build_pc_assets.py). */
object Pic {
    private val cache = HashMap<String, ImageBitmap?>()
    private lateinit var app: Context
    private lateinit var lang: JSONObject
    private lateinit var talks: JSONObject
    fun init(ctx: Context) {
        app = ctx.applicationContext
        lang = JSONObject(app.assets.open("pc/lang.json").bufferedReader().readText())
        talks = JSONObject(app.assets.open("pc/talks.json").bufferedReader().readText())
    }
    fun get(path: String): ImageBitmap? = cache.getOrPut(path) {
        runCatching { app.assets.open("pc/$path.webp").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
    }
    fun str(id: String, def: String = ""): String = lang.optString(id, def)
    /** Реплика мэра: section = intro | pass | fail | gift ... */
    fun talk(level: Int, section: String): String {
        val l = talks.optJSONObject(level.toString())?.optString(section) ?: ""
        if (l.isNotEmpty()) return l
        return talks.optJSONObject("general")?.optString(section) ?: ""
    }
    fun mood(level: Int, section: String): String = talks.optJSONObject(level.toString())?.optJSONObject("_mood")?.optString(section)?.ifEmpty { null } ?: "normal"
}

private val Context.store by preferencesDataStore("zastroyshchik")

class Settings(private val ctx: Context) {
    private val kDone = intPreferencesKey("career_done")
    private val kSound = booleanPreferencesKey("sound")
    private val kVib = booleanPreferencesKey("vibration")
    val careerDone: Flow<Int> = ctx.store.data.map { it[kDone] ?: 0 }
    val sound: Flow<Boolean> = ctx.store.data.map { it[kSound] ?: true }
    val vibration: Flow<Boolean> = ctx.store.data.map { it[kVib] ?: true }
    suspend fun setCareerDone(v: Int) = ctx.store.edit { if (v > (it[kDone] ?: 0)) it[kDone] = v }
    suspend fun setSound(v: Boolean) = ctx.store.edit { it[kSound] = v }
    suspend fun setVibration(v: Boolean) = ctx.store.edit { it[kVib] = v }
    suspend fun clear() = ctx.store.edit { it.clear() }
}

class Audio(private val ctx: Context) {
    var soundOn = true; var vibrationOn = true
    private var player: MediaPlayer? = null
    private val pool = SoundPool.Builder().setMaxStreams(6)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val ids = HashMap<String, Int>()
    init {
        listOf("buttonclick", "badclick", "moneyadd", "levelpass", "levelfail", "jobdrivestart", "jobworkerarrive", "dialogpopup", "goalscompleted", "tink", "tonk", "bubbleappear", "signbounce")
            .forEach { n -> runCatching { ctx.assets.openFd("pc/game/sounds/$n.ogg").use { ids[n] = pool.load(it, 1) } } }
    }
    fun music(name: String) {
        stopMusic(); if (!soundOn) return
        runCatching {
            val fd = ctx.assets.openFd("pc/music/$name.ogg")
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(fd.fileDescriptor, fd.startOffset, fd.length); fd.close(); isLooping = true; setVolume(0.55f, 0.55f); prepare(); start()
            }
        }
    }
    fun pause() { runCatching { player?.pause() } }
    fun resume() { if (soundOn) runCatching { player?.start() } }
    fun stopMusic() { runCatching { player?.release() }; player = null }
    fun play(name: String) { if (soundOn) ids[name]?.let { pool.play(it, 1f, 1f, 1, 0, 1f) } }
    fun vibrate(ms: Long = 25) {
        if (!vibrationOn) return
        val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        else @Suppress("DEPRECATION") (ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
        v?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }
    fun release() { stopMusic(); pool.release() }
}
