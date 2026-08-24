package com.audioextractor.app.player

import android.content.Intent
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * 前台媒体服务：提供通知栏/锁屏媒体控制。
 * 播放器实例由 PlaybackManager 全局持有，本服务只负责把 MediaSession 挂上去。
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        PlaybackManager.init(applicationContext)
        mediaSession = MediaSession.Builder(this, PlaybackManager.player!!).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        // 注意：不释放 PlaybackManager 的播放器，避免进程内 UI 状态丢失
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // 睡前场景：用户划掉任务卡片后继续播放，不停止
        // 默认实现会停止播放，这里故意不调用 super
    }
}
