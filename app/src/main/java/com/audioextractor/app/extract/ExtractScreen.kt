package com.audioextractor.app.extract

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.navigation.NavHostController
import com.audioextractor.app.R
import com.audioextractor.app.data.AudioItem
import com.audioextractor.app.data.AudioLibrary
import com.audioextractor.app.data.formatMs
import com.audioextractor.app.player.PlaybackManager
import com.audioextractor.app.ui.theme.AccentGradient
import com.audioextractor.app.ui.theme.GradientCyan
import com.audioextractor.app.ui.theme.GradientViolet
import com.audioextractor.app.ui.theme.SurfaceDarkVariant
import com.audioextractor.app.ui.theme.TextSecondary
import java.io.File
import java.util.UUID

@Composable
fun ExtractScreen(nav: NavHostController, sourceUri: Uri?) {
    val context = LocalContext.current

    if (sourceUri == null) {
        LaunchedEffect(Unit) { nav.popBackStack() }
        return
    }

    // ---------- 预览播放器 ----------
    val previewPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(sourceUri))
            prepare()
            playWhenReady = false
        }
    }
    DisposableEffect(Unit) { onDispose { previewPlayer.release() } }

    var durationMs by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        previewPlayer.addListener(object : Player.Listener {
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                val d = previewPlayer.duration
                if (d > 0 && durationMs == 0L) durationMs = d
            }
        })
    }

    // ---------- 截取区间（秒） ----------
    var startSec by remember { mutableFloatStateOf(0f) }
    var endSec by remember { mutableFloatStateOf(0f) }

    // ---------- 提取状态 ----------
    var extracting by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var doneItem by remember { mutableStateOf<AudioItem?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    // ---------- 打点标记（最多 6 个，升序） ----------
    val markers = remember { mutableStateListOf<Long>() }

    fun addMarker() {
        val pos = previewPlayer.currentPosition
        if (durationMs <= 0 || pos <= 0) return
        if (markers.any { kotlin.math.abs(it - pos) < 1000 }) {
            Toast.makeText(context, "该时间已有点位", Toast.LENGTH_SHORT).show()
            return
        }
        if (markers.size >= 6) {
            Toast.makeText(context, "最多 6 个点位，先删掉旧的", Toast.LENGTH_SHORT).show()
            return
        }
        markers.add(pos)
        markers.sort()
    }

    fun setAsStart(m: Long) {
        val sec = m / 1000f
        if (sec >= endSec) {
            Toast.makeText(context, "起点需在终点之前", Toast.LENGTH_SHORT).show()
            return
        }
        startSec = sec
    }

    fun setAsEnd(m: Long) {
        val sec = m / 1000f
        if (sec <= startSec) {
            Toast.makeText(context, "终点需在起点之后", Toast.LENGTH_SHORT).show()
            return
        }
        endSec = sec
    }

    val durSec = (durationMs / 1000f).coerceAtLeast(0f)
    LaunchedEffect(durSec) {
        if (durSec > 0f && endSec == 0f) endSec = durSec
    }

    fun startExtract() {
        val startMs = (startSec * 1000).toLong()
        val endMs = (endSec * 1000).toLong()
        if (endMs - startMs < 500) return
        extracting = true
        progress = 0f
        val outFile = File(AudioLibrary.audioDir(), "extract_${UUID.randomUUID().toString().substring(0, 8)}.m4a")
        Extractor.start(
            context, sourceUri, startMs, endMs, outFile,
            onProgress = { progress = it },
            onCompleted = { err ->
                extracting = false
                if (err != null) {
                    outFile.delete()
                    error = "提取失败：${err.message ?: err.javaClass.simpleName}"
                    return@start
                }
                // 生成封面（取截取起点的一帧）
                val thumbFile = File(AudioLibrary.thumbsDir(), "thumb_${UUID.randomUUID().toString().substring(0, 8)}.jpg")
                val thumbOk = Extractor.saveVideoThumb(context, sourceUri, startMs, thumbFile)
                if (!thumbOk) thumbFile.delete()

                val name = runCatching {
                    context.contentResolver.query(
                        sourceUri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null
                    )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                }.getOrNull()?.substringBeforeLast('.') ?: "提取音频"

                val item = AudioItem(
                    id = UUID.randomUUID().toString(),
                    title = name,
                    fileName = outFile.name,
                    durationMs = endMs - startMs,
                    source = AudioItem.Source.EXTRACT,
                    thumbName = thumbFile.name,
                    addedAt = System.currentTimeMillis(),
                )
                AudioLibrary.addItem(item)
                doneItem = item
            },
        )
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // 顶栏
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
            IconButton(onClick = {
                if (extracting) Extractor.cancel()
                nav.popBackStack()
            }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
            Text(stringResource(R.string.extract_from_video), fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }

        // 预览画面
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = previewPlayer
                        useController = true
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            // 打点按钮：记录当前播放时间
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable { addMarker() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Flag, "打点", tint = GradientCyan, modifier = Modifier.size(26.dp))
            }
        }

        // 时间轴区域
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 打点列表：点击试听，起/终设到滑块，× 删除
            if (markers.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    markers.forEach { m ->
                        MarkerChip(
                            timeMs = m,
                            isStart = kotlin.math.abs(m - startSec * 1000) < 500,
                            isEnd = kotlin.math.abs(m - endSec * 1000) < 500,
                            onSeek = { previewPlayer.seekTo(m) },
                            onSetStart = { setAsStart(m) },
                            onSetEnd = { setAsEnd(m) },
                            onDelete = { markers.remove(m) },
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                // 起点
                Text("起点", color = TextSecondary, fontSize = 12.sp)
                IconButton(onClick = { startSec = (startSec - 1).coerceAtLeast(0f) }, modifier = Modifier.size(30.dp)) {
                    Text("−1s", fontSize = 12.sp, color = GradientCyan)
                }
                IconButton(onClick = { startSec = (startSec + 1).coerceAtMost(endSec - 1) }, modifier = Modifier.size(30.dp)) {
                    Text("+1s", fontSize = 12.sp, color = GradientCyan)
                }
                Text(formatMs((startSec * 1000).toLong()), fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("总长 ${formatMs(durationMs)}", color = TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text(formatMs((endSec * 1000).toLong()), fontWeight = FontWeight.Bold)
                IconButton(onClick = { endSec = (endSec - 1).coerceAtLeast(startSec + 1) }, modifier = Modifier.size(30.dp)) {
                    Text("−1s", fontSize = 12.sp, color = GradientCyan)
                }
                IconButton(onClick = { endSec = (endSec + 1).coerceAtMost(durSec) }, modifier = Modifier.size(30.dp)) {
                    Text("+1s", fontSize = 12.sp, color = GradientCyan)
                }
                Text("终点", color = TextSecondary, fontSize = 12.sp)
            }

            if (durSec > 0f) {
                RangeSlider(
                    value = startSec..endSec,
                    valueRange = 0f..durSec,
                    onValueChange = { range: ClosedFloatingPointRange<Float> ->
                        if (range.endInclusive - range.start >= 1f) {
                            startSec = range.start
                            endSec = range.endInclusive
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (extracting) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.extracting) + " ${(progress * 100).toInt()}%",
                            color = TextSecondary, fontSize = 12.sp)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = {
                            Extractor.cancel()
                            extracting = false
                        }) {
                            Icon(Icons.Filled.Close, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.cancel))
                        }
                    }
                }
            } else {
                Button(
                    onClick = { startExtract() },
                    enabled = durSec > 0f && (endSec - startSec) >= 1f,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(AccentGradient, RoundedCornerShape(26.dp)),
                ) {
                    Text(stringResource(R.string.extract), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // 完成对话框
    if (doneItem != null) {
        AlertDialog(
            onDismissRequest = { doneItem = null; nav.popBackStack() },
            title = { Text(stringResource(R.string.extract_success)) },
            text = { Text(doneItem!!.title) },
            confirmButton = {
                TextButton(onClick = {
                    val item = doneItem
                    doneItem = null
                    val library = AudioLibrary.items.value
                    val index = library.indexOfFirst { it.id == item?.id }.coerceAtLeast(0)
                    PlaybackManager.playQueue(context, library, index)
                    nav.popBackStack()
                    nav.navigate(com.audioextractor.app.Routes.PLAYER)
                }) { Text(stringResource(R.string.go_listen)) }
            },
            dismissButton = {
                TextButton(onClick = { doneItem = null; nav.popBackStack() }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    // 错误对话框
    if (error != null) {
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("提取失败") },
            text = { Text(error!!) },
            confirmButton = {
                TextButton(onClick = { error = null }) { Text(stringResource(R.string.confirm)) }
            },
        )
    }
}

/** 打点 chip：点击时间=试听跳转；起/终=绑定到滑块；×=删除 */
@Composable
private fun MarkerChip(
    timeMs: Long,
    isStart: Boolean,
    isEnd: Boolean,
    onSeek: () -> Unit,
    onSetStart: () -> Unit,
    onSetEnd: () -> Unit,
    onDelete: () -> Unit,
) {
    val bg = when {
        isStart && isEnd -> GradientViolet.copy(alpha = 0.45f)
        isStart -> GradientViolet.copy(alpha = 0.30f)
        isEnd -> GradientCyan.copy(alpha = 0.30f)
        else -> SurfaceDarkVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            formatMs(timeMs),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onSeek)
                .padding(horizontal = 6.dp, vertical = 6.dp),
        )
        Text(
            "起",
            fontSize = 12.sp,
            color = if (isStart) GradientCyan else TextSecondary,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onSetStart)
                .padding(horizontal = 7.dp, vertical = 6.dp),
        )
        Text(
            "终",
            fontSize = 12.sp,
            color = if (isEnd) GradientCyan else TextSecondary,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onSetEnd)
                .padding(horizontal = 7.dp, vertical = 6.dp),
        )
        Icon(
            Icons.Filled.Close,
            "删除点位",
            tint = TextSecondary,
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .clickable(onClick = onDelete)
                .padding(3.dp),
        )
    }
}
