package com.audioextractor.app.data

import java.io.File

/** 曲库中的一条音频 */
data class AudioItem(
    val id: String,               // uuid，唯一标识
    val title: String,            // 显示标题
    val fileName: String,         // 私有目录 audio/ 下的文件名
    val durationMs: Long,
    val source: Source,
    val thumbName: String?,       // 私有目录 thumbs/ 下的封面文件名（视频帧），null 则用渐变占位
    val addedAt: Long,
) {
    enum class Source { EXTRACT, IMPORT }
}

/** 收藏夹 */
data class Collection(
    val id: String,
    val name: String,
    val trackIds: List<String>,   // 有序的 AudioItem.id 列表
    val createdAt: Long,
)

/** 毫秒 → mm:ss 或 h:mm:ss */
fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s)
        else "%02d:%02d".format(m, s)
}
