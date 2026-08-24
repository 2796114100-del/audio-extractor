package com.audioextractor.app.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.audioextractor.app.data.AudioItem
import com.audioextractor.app.data.AudioLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** 播放模式 */
enum class PlayMode { SEQUENCE, REPEAT_ONE, SHUFFLE }

/**
 * 全局播放器单例：UI 与前台服务共享同一个 ExoPlayer，
 * 锁屏播放由 PlaybackService 提供通知栏媒体控制。
 */
object PlaybackManager {

    private var exoPlayer: ExoPlayer? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _isPlaying = MutableStateFlow(false)
    private val _current = MutableStateFlow<AudioItem?>(null)
    private val _mode = MutableStateFlow(PlayMode.SEQUENCE)
    private val _sleepRemainingMs = MutableStateFlow<Long?>(null)

    val isPlaying: StateFlow<Boolean> get() = _isPlaying
    val current: StateFlow<AudioItem?> get() = _current
    val mode: StateFlow<PlayMode> get() = _mode
    val sleepRemainingMs: StateFlow<Long?> get() = _sleepRemainingMs

    private var sleepJob: Job? = null
    private var sleepDeadline = 0L

    val player: ExoPlayer? get() = exoPlayer

    /** 幂等初始化，App 启动和 Service 创建都会调用 */
    fun init(context: Context) {
        if (exoPlayer != null) return
        exoPlayer = ExoPlayer.Builder(context.applicationContext).build().also { exo ->
            exo.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _isPlaying.value = isPlaying
                }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    _current.value = mediaItem?.mediaId
                        ?.let { id -> AudioLibrary.items.value.find { it.id == id } }
                }
            })
        }
    }

    /** 按列表播放，从 startIndex 开始 */
    fun playQueue(context: Context, items: List<AudioItem>, startIndex: Int) {
        if (items.isEmpty()) return
        val exo = exoPlayer ?: run { init(context); exoPlayer!! }
        val mediaItems = items.map {
            MediaItem.Builder()
                .setMediaId(it.id)
                .setUri(Uri.fromFile(AudioLibrary.fileOf(it)))
                .build()
        }
        exo.setMediaItems(mediaItems, startIndex.coerceIn(0, items.size - 1), 0)
        exo.prepare()
        startService(context)
        applyModeToPlayer()
        exo.play()
    }

    fun toggle(context: Context) {
        val exo = exoPlayer ?: return
        if (exo.isPlaying) {
            exo.pause()
        } else {
            startService(context)
            exo.play()
        }
    }

    fun next() { exoPlayer?.seekToNextMediaItem() }
    fun previous() { exoPlayer?.seekToPreviousMediaItem() }

    fun seekTo(ms: Long) { exoPlayer?.seekTo(ms) }
    fun currentPosition(): Long = exoPlayer?.currentPosition ?: 0L
    fun duration(): Long = exoPlayer?.duration?.takeIf { it > 0 } ?: 0L

    /** 顺序 → 单曲 → 随机 → 顺序 */
    fun cycleMode() {
        _mode.value = when (_mode.value) {
            PlayMode.SEQUENCE -> PlayMode.REPEAT_ONE
            PlayMode.REPEAT_ONE -> PlayMode.SHUFFLE
            PlayMode.SHUFFLE -> PlayMode.SEQUENCE
        }
        applyModeToPlayer()
    }

    private fun applyModeToPlayer() {
        val exo = exoPlayer ?: return
        when (_mode.value) {
            PlayMode.SEQUENCE -> {
                exo.shuffleModeEnabled = false
                exo.repeatMode = Player.REPEAT_MODE_ALL
            }
            PlayMode.REPEAT_ONE -> {
                exo.shuffleModeEnabled = false
                exo.repeatMode = Player.REPEAT_MODE_ONE
            }
            PlayMode.SHUFFLE -> {
                exo.shuffleModeEnabled = true
                exo.repeatMode = Player.REPEAT_MODE_ALL
            }
        }
    }

    // ---------- 定时关闭 ----------

    fun setSleepTimer(ms: Long) {
        sleepJob?.cancel()
        sleepDeadline = SystemClock.uptimeMillis() + ms
        _sleepRemainingMs.value = ms
        sleepJob = scope.launch {
            while (_sleepRemainingMs.value != null) {
                delay(1000)
                val left = sleepDeadline - SystemClock.uptimeMillis()
                if (left <= 0) {
                    exoPlayer?.pause()
                    _sleepRemainingMs.value = null
                    break
                }
                _sleepRemainingMs.value = left
            }
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        _sleepRemainingMs.value = null
    }

    /** 播放完成后（定时到点）由播放页展示提示 */
    private fun startService(context: Context) {
        ContextCompat.startForegroundService(
            context,
            Intent(context, PlaybackService::class.java)
        )
    }
}
