package com.audioextractor.app.extract

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import java.io.File

/**
 * 视频 → 音频提取（Media3 Transformer 1.4.1）。
 * 只保留音频轨（setRemoveVideo(true)）：源音频是 AAC 时快速拷贝不重编码，否则转码 AAC 192kbps。
 * 1.4.x 的 Listener 只有 onCompleted/onError，进度用 getProgress(ProgressHolder) 轮询。
 */
object Extractor {

    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun isRunning(): Boolean = activeTransformer != null

    fun start(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long,
        outputFile: File,
        onProgress: (Float) -> Unit,          // 0..1，主线程回调
        onCompleted: (Exception?) -> Unit,     // null = 成功，主线程回调
    ) {
        val mediaItem = MediaItem.Builder()
            .setUri(sourceUri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs)
                    .setEndPositionMs(endMs)
                    .build()
            )
            .build()
        val edited = EditedMediaItem.Builder(mediaItem).setRemoveVideo(true).build()
        val composition = Composition.Builder(
            EditedMediaItemSequence(edited)
        ).build()

        val transformer = Transformer.Builder(context)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    activeTransformer = null
                    mainHandler.post { onCompleted(null) }
                }
                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exception: ExportException,
                ) {
                    activeTransformer = null
                    mainHandler.post { onCompleted(exception) }
                }
            })
            .build()

        activeTransformer = transformer
        try {
            transformer.start(composition, outputFile.absolutePath)
            startProgressPolling(transformer, onProgress)
        } catch (e: Exception) {
            activeTransformer = null
            onCompleted(e)
        }
    }

    fun cancel() {
        activeTransformer?.cancel()
    }

    /** 每 200ms 轮询一次进度，直到转换结束 */
    private fun startProgressPolling(transformer: Transformer, onProgress: (Float) -> Unit) {
        val holder = ProgressHolder()
        val poller = object : Runnable {
            override fun run() {
                // 转换已结束（onCompleted/onError 会把 activeTransformer 置空）
                if (activeTransformer !== transformer) return
                try {
                    val state = transformer.getProgress(holder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        mainHandler.post { onProgress(holder.progress / 100f) }
                    }
                } catch (_: Exception) {
                    // 转换结束瞬间的竞态，忽略
                }
                mainHandler.postDelayed(this, 200)
            }
        }
        mainHandler.post(poller)
    }

    /** 提取视频某帧作为封面，缩到约 360px 宽存为 JPEG。返回是否成功 */
    fun saveVideoThumb(context: Context, uri: Uri, atMs: Long, outFile: File): Boolean {
        return try {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(context, uri)
                val frame = mmr.getFrameAtTime(
                    atMs.coerceAtLeast(0) * 1000,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: return false
                val scale = 360f / frame.width
                val scaled = Bitmap.createScaledBitmap(
                    frame,
                    (frame.width * scale).toInt().coerceAtLeast(1),
                    (frame.height * scale).toInt().coerceAtLeast(1),
                    true
                )
                outFile.outputStream().use {
                    scaled.compress(Bitmap.CompressFormat.JPEG, 85, it)
                }
                true
            } finally {
                mmr.release()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
