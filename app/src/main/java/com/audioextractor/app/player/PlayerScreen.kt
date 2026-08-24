package com.audioextractor.app.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.audioextractor.app.R
import com.audioextractor.app.data.AudioItem
import com.audioextractor.app.data.AudioLibrary
import com.audioextractor.app.data.formatMs
import com.audioextractor.app.library.TrackThumb
import com.audioextractor.app.ui.theme.AccentGradient
import com.audioextractor.app.ui.theme.GradientCyan
import com.audioextractor.app.ui.theme.GradientViolet
import com.audioextractor.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(nav: NavHostController) {
    val context = LocalContext.current
    val current by PlaybackManager.current.collectAsState()
    val isPlaying by PlaybackManager.isPlaying.collectAsState()
    val mode by PlaybackManager.mode.collectAsState()
    val sleepMs by PlaybackManager.sleepRemainingMs.collectAsState()
    val collections by AudioLibrary.collections.collectAsState()

    var positionMs by remember { mutableLongStateOf(0L) }
    var sliderDragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableLongStateOf(0L) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showCollectionSheet by remember { mutableStateOf(false) }
    var showCustomSleepDialog by remember { mutableStateOf(false) }
    var customMinutes by remember { mutableStateOf("") }

    // 每 500ms 刷新播放进度
    LaunchedEffect(Unit) {
        while (isActive) {
            positionMs = PlaybackManager.currentPosition()
            delay(500)
        }
    }

    if (current == null) {
        // 没有播放内容，退回曲库
        LaunchedEffect(Unit) { nav.popBackStack() }
        return
    }
    val item = current!!

    val duration = PlaybackManager.duration()
    val totalMs = if (duration > 0) duration else item.durationMs

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // 顶栏
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
            IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
            Text("正在播放", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { showCollectionSheet = true }) {
                Icon(Icons.Filled.PlaylistAdd, "加入收藏夹", tint = TextSecondary)
            }
            IconButton(onClick = { showSleepSheet = true }) {
                Icon(Icons.Filled.Timer, "定时关闭", tint = if (sleepMs != null) GradientCyan else TextSecondary)
            }
        }

        // 封面区
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .size(250.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(AccentGradient),
                contentAlignment = Alignment.Center,
            ) {
                val thumbFile = androidx.compose.runtime.remember(item.id) { AudioLibrary.thumbOf(item) }
                val bitmap by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, item.id) {
                    value = thumbFile?.takeIf { it.exists() }
                        ?.let { android.graphics.BitmapFactory.decodeFile(it.absolutePath) }
                }
                if (bitmap != null) {
                    androidx.compose.foundation.Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Filled.PlayArrow, null, tint = Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(90.dp))
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(
                item.title,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (item.source == AudioItem.Source.EXTRACT) "视频提取" else "导入音频",
                color = TextSecondary,
                fontSize = 13.sp,
            )
        }

        // 进度条
        Column(Modifier.padding(horizontal = 16.dp)) {
            val shown = if (sliderDragging) dragPosition else positionMs
            Slider(
                value = shown.toFloat().coerceIn(0f, totalMs.toFloat().coerceAtLeast(1f)),
                valueRange = 0f..totalMs.toFloat().coerceAtLeast(1f),
                onValueChange = { sliderDragging = true; dragPosition = it.toLong() },
                onValueChangeFinished = {
                    PlaybackManager.seekTo(dragPosition)
                    sliderDragging = false
                },
            )
            Row(Modifier.fillMaxWidth()) {
                Text(formatMs(shown), fontSize = 12.sp, color = TextSecondary)
                Spacer(Modifier.weight(1f))
                Text(formatMs(totalMs), fontSize = 12.sp, color = TextSecondary)
            }
            Spacer(Modifier.height(6.dp))
        }

        // 控制区
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
        ) {
            IconButton(onClick = { PlaybackManager.cycleMode() }) {
                Icon(
                    when (mode) {
                        PlayMode.SEQUENCE -> Icons.Filled.Repeat
                        PlayMode.REPEAT_ONE -> Icons.Filled.RepeatOne
                        PlayMode.SHUFFLE -> Icons.Filled.Shuffle
                    },
                    contentDescription = null,
                    tint = if (mode == PlayMode.SEQUENCE) TextSecondary else GradientCyan,
                    modifier = Modifier.size(26.dp),
                )
            }
            IconButton(onClick = { PlaybackManager.previous() }) {
                Icon(Icons.Filled.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(38.dp))
            }
            // 播放/暂停大按钮
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(AccentGradient, CircleShape)
                    .clickable { PlaybackManager.toggle(context) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    null,
                    tint = Color.White,
                    modifier = Modifier.size(38.dp),
                )
            }
            IconButton(onClick = { PlaybackManager.next() }) {
                Icon(Icons.Filled.SkipNext, null, tint = Color.White, modifier = Modifier.size(38.dp))
            }
            IconButton(onClick = { showSleepSheet = true }) {
                Icon(
                    Icons.Filled.Timer,
                    null,
                    tint = if (sleepMs != null) GradientCyan else TextSecondary,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        // 定时关闭剩余时间提示
        if (sleepMs != null) {
            Text(
                "定时关闭 · 剩余 ${formatMs(sleepMs!!)}",
                color = GradientCyan,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            )
        }
    }

    // ---------- 定时关闭面板 ----------
    if (showSleepSheet) {
        ModalBottomSheet(onDismissRequest = { showSleepSheet = false }) {
            Column(Modifier.padding(bottom = 28.dp)) {
                Text(
                    stringResource(R.string.sleep_timer),
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                val options = listOf(
                    15_000L to stringResource(R.string.sleep_15),
                    30_000L to stringResource(R.string.sleep_30),
                    45_000L to stringResource(R.string.sleep_45),
                    60_000L to stringResource(R.string.sleep_60),
                )
                options.forEach { (ms, label) ->
                    SleepOption(label, active = sleepMs != null) {
                        PlaybackManager.setSleepTimer(ms)
                        showSleepSheet = false
                    }
                }
                SleepOption(stringResource(R.string.sleep_custom), active = false) {
                    showSleepSheet = false
                    showCustomSleepDialog = true
                }
                if (sleepMs != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SleepOption(stringResource(R.string.sleep_off), active = true) {
                        PlaybackManager.cancelSleepTimer()
                        showSleepSheet = false
                    }
                }
            }
        }
    }

    // 自定义定时
    if (showCustomSleepDialog) {
        AlertDialog(
            onDismissRequest = { showCustomSleepDialog = false },
            title = { Text(stringResource(R.string.sleep_custom)) },
            text = {
                OutlinedTextField(
                    value = customMinutes,
                    onValueChange = { customMinutes = it.filter(Char::isDigit) },
                    label = { Text("分钟") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val min = customMinutes.toLongOrNull()
                    if (min != null && min > 0) {
                        PlaybackManager.setSleepTimer(min * 60_000L)
                        customMinutes = ""
                        showCustomSleepDialog = false
                    }
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showCustomSleepDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    // ---------- 加入收藏夹 ----------
    if (showCollectionSheet) {
        ModalBottomSheet(onDismissRequest = { showCollectionSheet = false }) {
            Column(Modifier.padding(bottom = 28.dp)) {
                Text(
                    stringResource(R.string.add_to_collection),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                if (collections.isEmpty()) {
                    Text(
                        "还没有收藏夹，先新建一个",
                        color = TextSecondary,
                        modifier = Modifier.padding(20.dp),
                    )
                } else {
                    collections.forEach { c ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    AudioLibrary.addToCollection(c.id, item.id)
                                    showCollectionSheet = false
                                }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                        ) {
                            Text(c.name, modifier = Modifier.weight(1f))
                            if (item.id in c.trackIds) {
                                Icon(Icons.Filled.PlaylistAdd, null, tint = GradientCyan, modifier = Modifier.size(18.dp))
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepOption(label: String, active: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Text(label, color = if (active) GradientCyan else Color.White)
        Spacer(Modifier.weight(1f))
        if (active) {
            Icon(Icons.Filled.Repeat, null, tint = GradientCyan, modifier = Modifier.size(18.dp))
        }
    }
}
