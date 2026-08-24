package com.audioextractor.app.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.audioextractor.app.R
import com.audioextractor.app.Routes
import com.audioextractor.app.data.AudioItem
import com.audioextractor.app.data.AudioLibrary
import com.audioextractor.app.data.Collection
import com.audioextractor.app.data.formatMs
import com.audioextractor.app.player.PlaybackManager
import com.audioextractor.app.ui.theme.AccentGradient
import com.audioextractor.app.ui.theme.GradientCyan
import com.audioextractor.app.ui.theme.GradientViolet
import com.audioextractor.app.ui.theme.SurfaceDarkVariant
import com.audioextractor.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(nav: NavHostController) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val items by AudioLibrary.items.collectAsState()
    val collections by AudioLibrary.collections.collectAsState()
    val current by PlaybackManager.current.collectAsState()
    val isPlaying by PlaybackManager.isPlaying.collectAsState()

    var tabIndex by remember { mutableStateOf(0) }
    var showAddSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<AudioItem?>(null) }
    var deleteTarget by remember { mutableStateOf<AudioItem?>(null) }
    var addToCollectionTarget by remember { mutableStateOf<AudioItem?>(null) }
    var renameCollectionTarget by remember { mutableStateOf<Collection?>(null) }
    var deleteCollectionTarget by remember { mutableStateOf<Collection?>(null) }
    var openedCollection by remember { mutableStateOf<Collection?>(null) }
    var newCollectionName by remember { mutableStateOf("") }
    var showNewCollectionDialog by remember { mutableStateOf(false) }
    var exportTarget by remember { mutableStateOf<AudioItem?>(null) }

    // ---- 系统文件选择器 ----
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) nav.navigate(Routes.extract(uri.toString()))
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val item = AudioLibrary.importAudio(context, uri)
            scope.launch {
                snackbarHostState.showSnackbar(
                    if (item != null) context.getString(R.string.import_success) else "导入失败"
                )
            }
        }
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument()) { outUri: Uri? ->
        val item = exportTarget
        exportTarget = null
        if (outUri != null && item != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(outUri)?.use { out ->
                    AudioLibrary.fileOf(item).inputStream().use { it.copyTo(out) }
                }
            }.isSuccess
            scope.launch {
                snackbarHostState.showSnackbar(if (ok) "已保存到所选位置" else "保存失败")
            }
        }
    }

    fun startExport(item: AudioItem) {
        exportTarget = item
        val mime = when (item.fileName.substringAfterLast('.', "m4a").lowercase()) {
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            else -> "audio/mp4"
        }
        exportPicker.launch(item.title + "." + item.fileName.substringAfterLast('.', "m4a"))
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            GradientFab { showAddSheet = true }
        },
        bottomBar = {
            if (current != null) {
                MiniPlayerBar(
                    item = current!!,
                    isPlaying = isPlaying,
                    onClick = { nav.navigate(Routes.PLAYER) },
                    onToggle = { PlaybackManager.toggle(context) },
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            // 标题
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp),
            )
            TabRow(selectedTabIndex = tabIndex) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 },
                    text = { Text(stringResource(R.string.tab_tracks)) })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 },
                    text = { Text(stringResource(R.string.tab_collections)) })
            }

            when {
                openedCollection != null -> CollectionDetail(
                    collection = openedCollection!!,
                    onBack = { openedCollection = null },
                    onRemoveTrack = { AudioLibrary.removeFromCollection(openedCollection!!.id, it) },
                    onPlayAll = { tracks ->
                        PlaybackManager.playQueue(context, tracks, 0)
                        nav.navigate(Routes.PLAYER)
                    },
                )
                tabIndex == 0 -> TrackList(
                    items = items,
                    onPlay = { index ->
                        PlaybackManager.playQueue(context, items, index)
                        nav.navigate(Routes.PLAYER)
                    },
                    onRename = { renameTarget = it },
                    onDelete = { deleteTarget = it },
                    onAddToCollection = { addToCollectionTarget = it },
                    onExport = { startExport(it) },
                )
                else -> CollectionGrid(
                    collections = collections,
                    onOpen = { openedCollection = it },
                    onRename = { renameCollectionTarget = it },
                    onDelete = { deleteCollectionTarget = it },
                    onCreate = { showNewCollectionDialog = true },
                )
            }
        }
    }

    // ---- 底部弹层：提取 / 导入 ----
    if (showAddSheet) {
        ModalBottomSheet(onDismissRequest = { showAddSheet = false }) {
            Column(Modifier.padding(bottom = 24.dp)) {
                SheetItem(Icons.Filled.MusicNote, stringResource(R.string.extract_from_video)) {
                    showAddSheet = false
                    videoPicker.launch(arrayOf("video/*"))
                }
                SheetItem(Icons.Filled.PlaylistAdd, stringResource(R.string.import_audio)) {
                    showAddSheet = false
                    audioPicker.launch(arrayOf("audio/*"))
                }
            }
        }
    }

    // ---- 加入收藏夹 ----
    if (addToCollectionTarget != null) {
        val target = addToCollectionTarget!!
        ModalBottomSheet(onDismissRequest = { addToCollectionTarget = null }) {
            Column(Modifier.padding(bottom = 24.dp)) {
                Text(
                    "加入收藏夹",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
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
                                    AudioLibrary.addToCollection(c.id, target.id)
                                    addToCollectionTarget = null
                                    scope.launch { snackbarHostState.showSnackbar("已加入「${c.name}」") }
                                }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                        ) {
                            Icon(Icons.Filled.FolderOpen, null, tint = TextSecondary,
                                modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(14.dp))
                            Text(c.name, modifier = Modifier.weight(1f))
                            if (target.id in c.trackIds) {
                                Icon(Icons.Filled.Check, null, tint = GradientCyan)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
                TextButton(
                    onClick = { showNewCollectionDialog = true; addToCollectionTarget = null },
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp),
                ) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.new_collection))
                }
            }
        }
    }

    // ---- 新建收藏夹 ----
    if (showNewCollectionDialog) {
        AlertDialog(
            onDismissRequest = { showNewCollectionDialog = false },
            title = { Text(stringResource(R.string.new_collection)) },
            text = {
                OutlinedTextField(
                    value = newCollectionName,
                    onValueChange = { newCollectionName = it },
                    placeholder = { Text(stringResource(R.string.collection_name)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newCollectionName.trim().ifEmpty { "我的收藏" }
                    AudioLibrary.addCollection(name)
                    newCollectionName = ""
                    showNewCollectionDialog = false
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showNewCollectionDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    // ---- 重命名曲目 ----
    if (renameTarget != null) {
        var name by remember(renameTarget) { mutableStateOf(renameTarget!!.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.rename)) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    AudioLibrary.renameItem(renameTarget!!.id, name)
                    renameTarget = null
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    // ---- 重命名收藏夹 ----
    if (renameCollectionTarget != null) {
        var name by remember(renameCollectionTarget) { mutableStateOf(renameCollectionTarget!!.name) }
        AlertDialog(
            onDismissRequest = { renameCollectionTarget = null },
            title = { Text(stringResource(R.string.rename)) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    AudioLibrary.renameCollection(renameCollectionTarget!!.id, name)
                    renameCollectionTarget = null
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { renameCollectionTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    // ---- 删除确认 ----
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    AudioLibrary.removeItem(deleteTarget!!.id)
                    deleteTarget = null
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    if (deleteCollectionTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteCollectionTarget = null },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    AudioLibrary.removeCollection(deleteCollectionTarget!!.id)
                    deleteCollectionTarget = null
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteCollectionTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

// ================= 渐变 FAB =================

@Composable
private fun GradientFab(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(58.dp)
            .background(AccentGradient, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Add, null, tint = Color.White, modifier = Modifier.size(30.dp))
    }
}

// ================= 曲目列表 =================

@Composable
private fun TrackList(
    items: List<AudioItem>,
    onPlay: (Int) -> Unit,
    onRename: (AudioItem) -> Unit,
    onDelete: (AudioItem) -> Unit,
    onAddToCollection: (AudioItem) -> Unit,
    onExport: (AudioItem) -> Unit,
) {
    if (items.isEmpty()) {
        EmptyState(stringResource(R.string.empty_library), stringResource(R.string.empty_library_hint))
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(items) { index, item ->
            TrackCard(
                item = item,
                onClick = { onPlay(index) },
                onRename = { onRename(item) },
                onDelete = { onDelete(item) },
                onAddToCollection = { onAddToCollection(item) },
                onExport = { onExport(item) },
            )
        }
    }
}

@Composable
private fun TrackCard(
    item: AudioItem,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onAddToCollection: () -> Unit,
    onExport: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceDarkVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        TrackThumb(item, size = 52.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                buildString {
                    append(formatMs(item.durationMs))
                    append(" · ")
                    append(if (item.source == AudioItem.Source.EXTRACT) "提取" else "导入")
                },
                color = TextSecondary,
                fontSize = 12.sp,
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, "更多", tint = TextSecondary)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.add_to_collection)) },
                    leadingIcon = { Icon(Icons.Filled.PlaylistAdd, null) },
                    onClick = { menuOpen = false; onAddToCollection() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.rename)) },
                    leadingIcon = { Icon(Icons.Filled.Edit, null) },
                    onClick = { menuOpen = false; onRename() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.save_to_device)) },
                    leadingIcon = { Icon(Icons.Filled.SaveAlt, null) },
                    onClick = { menuOpen = false; onExport() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.delete)) },
                    leadingIcon = { Icon(Icons.Filled.Delete, null) },
                    onClick = { menuOpen = false; onDelete() },
                )
            }
        }
    }
}

// ================= 收藏夹网格 =================

@Composable
private fun CollectionGrid(
    collections: List<Collection>,
    onOpen: (Collection) -> Unit,
    onRename: (Collection) -> Unit,
    onDelete: (Collection) -> Unit,
    onCreate: () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "new") {
            NewCollectionCard(onClick = onCreate)
        }
        items(collections, key = { it.id }) { c ->
            CollectionCard(c, onOpen = { onOpen(c) }, onRename = { onRename(c) }, onDelete = { onDelete(c) })
        }
        if (collections.isEmpty()) {
            item(key = "empty-hint") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                ) {
                    Text(stringResource(R.string.empty_collections), color = TextSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.empty_collections_hint),
                        color = TextSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun NewCollectionCard(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(120.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceDarkVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.Add, null, tint = TextSecondary, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.new_collection), color = TextSecondary)
        }
    }
}

@Composable
private fun CollectionCard(
    c: Collection,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .height(120.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        GradientViolet.copy(alpha = 0.25f),
                        GradientCyan.copy(alpha = 0.25f),
                    )
                )
            )
            .clickable(onClick = onOpen),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.FolderOpen, null, tint = GradientCyan, modifier = Modifier.size(26.dp))
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.MoreVert, "更多", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.rename)) },
                            leadingIcon = { Icon(Icons.Filled.Edit, null) },
                            onClick = { menuOpen = false; onRename() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete)) },
                            leadingIcon = { Icon(Icons.Filled.Delete, null) },
                            onClick = { menuOpen = false; onDelete() },
                        )
                    }
                }
            }
            Column {
                Text(c.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text("${c.trackIds.size} 首", color = TextSecondary, fontSize = 12.sp)
            }
        }
    }
}

// ================= 收藏夹详情 =================

@Composable
private fun CollectionDetail(
    collection: Collection,
    onBack: () -> Unit,
    onRemoveTrack: (String) -> Unit,
    onPlayAll: (List<AudioItem>) -> Unit,
) {
    val items by AudioLibrary.items.collectAsState()
    val tracks = collection.trackIds.mapNotNull { id -> items.find { it.id == id } }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
            Text(collection.name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onPlayAll(tracks) }, enabled = tracks.isNotEmpty()) {
                Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(4.dp))
                Text("播放全部")
            }
        }
        if (tracks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.empty_collection_tracks), color = TextSecondary)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(tracks) { index, item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(SurfaceDarkVariant)
                            .clickable { onPlayAll(tracks) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text("${index + 1}", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(24.dp))
                        TrackThumb(item, size = 44.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatMs(item.durationMs), color = TextSecondary, fontSize = 12.sp)
                        }
                        IconButton(onClick = { onRemoveTrack(item.id) }) {
                            Icon(Icons.Filled.Close, "移出收藏夹", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

// ================= 迷你播放条 =================

@Composable
private fun MiniPlayerBar(
    item: AudioItem,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggle: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(SurfaceDarkVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        TrackThumb(item, size = 40.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(
                if (isPlaying) "正在播放" else "已暂停",
                color = TextSecondary,
                fontSize = 12.sp,
            )
        }
        IconButton(onClick = onToggle) {
            Icon(
                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = GradientCyan,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

// ================= 封面缩略图（有视频帧用帧，否则渐变占位） =================

@Composable
fun TrackThumb(item: AudioItem, size: androidx.compose.ui.unit.Dp) {
    val thumbFile = remember(item.id) { AudioLibrary.thumbOf(item) }
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, item.id) {
        value = thumbFile?.takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.absolutePath) }
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(thumbGradient(item.id)),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap = bitmap!!.asImageBitmap(), contentDescription = null,
                modifier = Modifier.fillMaxSize())
        } else {
            Icon(
                Icons.Filled.MusicNote,
                null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(size / 2),
            )
        }
    }
}

private fun thumbGradient(id: String): Brush {
    val palettes = listOf(
        listOf(Color(0xFF6C5CE7), Color(0xFF4834D4)),
        listOf(Color(0xFF00CEC9), Color(0xFF0984E3)),
        listOf(Color(0xFFFD79A8), Color(0xFF6C5CE7)),
        listOf(Color(0xFFFDCB6E), Color(0xFFE17055)),
    )
    val p = palettes[(id.hashCode() and Int.MAX_VALUE) % palettes.size]
    return Brush.linearGradient(p)
}

// ================= 通用小组件 =================

@Composable
private fun SheetItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Icon(icon, null, tint = GradientCyan, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, fontSize = 15.sp)
    }
}

@Composable
private fun EmptyState(title: String, hint: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Icon(Icons.Filled.MusicNote, null, tint = TextSecondary.copy(alpha = 0.6f), modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(14.dp))
            Text(title, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(hint, color = TextSecondary, fontSize = 13.sp)
        }
    }
}
