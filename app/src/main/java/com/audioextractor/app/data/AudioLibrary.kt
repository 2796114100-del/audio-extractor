package com.audioextractor.app.data

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * 曲库：内存 StateFlow + library.json 持久化。
 * 音频文件存在私有目录 filesDir/audio/，封面在 filesDir/thumbs/。
 */
object AudioLibrary {

    private val _items = MutableStateFlow<List<AudioItem>>(emptyList())
    private val _collections = MutableStateFlow<List<Collection>>(emptyList())
    val items: StateFlow<List<AudioItem>> get() = _items
    val collections: StateFlow<List<Collection>> get() = _collections

    private lateinit var appContext: Context
    private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        appContext = context.applicationContext
        loaded = true
        audioDir().mkdirs()
        thumbsDir().mkdirs()
        load()
    }

    // ---------- 文件位置 ----------

    fun audioDir() = File(appContext.filesDir, "audio")
    fun thumbsDir() = File(appContext.filesDir, "thumbs")
    fun fileOf(item: AudioItem) = File(audioDir(), item.fileName)
    fun thumbOf(item: AudioItem) = item.thumbName?.let { File(thumbsDir(), it) }
    private fun jsonFile() = File(appContext.filesDir, "library.json")

    // ---------- 增删改 ----------

    fun addItem(item: AudioItem) {
        _items.value = _items.value + item
        save()
    }

    fun renameItem(id: String, newTitle: String) {
        _items.value = _items.value.map { if (it.id == id) it.copy(title = newTitle.trim()) else it }
        save()
    }

    fun removeItem(id: String) {
        val item = _items.value.find { it.id == id } ?: return
        // 同时删掉音频文件和封面文件
        fileOf(item).delete()
        thumbOf(item)?.delete()
        _items.value = _items.value.filterNot { it.id == id }
        _collections.value = _collections.value.map { c ->
            c.copy(trackIds = c.trackIds.filterNot { it == id })
        }
        save()
    }

    fun addCollection(name: String) {
        val c = Collection(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { "未命名收藏夹" },
            trackIds = emptyList(),
            createdAt = System.currentTimeMillis(),
        )
        _collections.value = _collections.value + c
        save()
    }

    fun renameCollection(id: String, newName: String) {
        _collections.value = _collections.value.map {
            if (it.id == id) it.copy(name = newName.trim().ifEmpty { "未命名收藏夹" }) else it
        }
        save()
    }

    fun removeCollection(id: String) {
        _collections.value = _collections.value.filterNot { it.id == id }
        save()
    }

    /** 把曲目加入收藏夹，已存在则忽略 */
    fun addToCollection(colId: String, trackId: String) {
        _collections.value = _collections.value.map { c ->
            if (c.id == colId && trackId !in c.trackIds) c.copy(trackIds = c.trackIds + trackId) else c
        }
        save()
    }

    fun removeFromCollection(colId: String, trackId: String) {
        _collections.value = _collections.value.map { c ->
            if (c.id == colId) c.copy(trackIds = c.trackIds.filterNot { it == trackId }) else c
        }
        save()
    }

    // ---------- 导入音频文件（不转码，原样复制） ----------

    fun importAudio(context: Context, uri: Uri): AudioItem? {
        return try {
            val resolver = context.contentResolver
            val displayName = queryDisplayName(resolver, uri) ?: "导入音频"
            val ext = displayName.substringAfterLast('.', "m4a")
            val fileName = "import_${UUID.randomUUID().toString().substring(0, 8)}.$ext"
            val target = File(audioDir(), fileName)
            resolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null

            val durationMs = MediaMetadataRetriever().use { mmr ->
                mmr.setDataSource(context, uri)
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            }

            val item = AudioItem(
                id = UUID.randomUUID().toString(),
                title = displayName.substringBeforeLast('.'),
                fileName = fileName,
                durationMs = durationMs,
                source = AudioItem.Source.IMPORT,
                thumbName = null,
                addedAt = System.currentTimeMillis(),
            )
            addItem(item)
            item
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
        return try {
            resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        } catch (e: Exception) { null }
    }

    // ---------- 持久化 ----------

    private fun save() {
        try {
            val root = JSONObject()
            val itemsArr = JSONArray()
            _items.value.forEach { it ->
                itemsArr.put(JSONObject().apply {
                    put("id", it.id); put("title", it.title); put("fileName", it.fileName)
                    put("durationMs", it.durationMs)
                    put("source", it.source.name)
                    put("thumbName", it.thumbName ?: JSONObject.NULL)
                    put("addedAt", it.addedAt)
                })
            }
            val colsArr = JSONArray()
            _collections.value.forEach { c ->
                colsArr.put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("createdAt", c.createdAt)
                    put("trackIds", JSONArray(c.trackIds))
                })
            }
            root.put("items", itemsArr)
            root.put("collections", colsArr)
            jsonFile().writeText(root.toString())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun load() {
        try {
            val text = jsonFile().readText()
            val root = JSONObject(text)
            val loadedItems = mutableListOf<AudioItem>()
            val itemsArr = root.optJSONArray("items") ?: JSONArray()
            for (i in 0 until itemsArr.length()) {
                val o = itemsArr.getJSONObject(i)
                loadedItems.add(AudioItem(
                    id = o.getString("id"),
                    title = o.optString("title", "未命名"),
                    fileName = o.getString("fileName"),
                    durationMs = o.optLong("durationMs", 0L),
                    source = runCatching { AudioItem.Source.valueOf(o.optString("source", "IMPORT")) }.getOrDefault(AudioItem.Source.IMPORT),
                    thumbName = if (o.isNull("thumbName")) null else o.optString("thumbName"),
                    addedAt = o.optLong("addedAt", 0L),
                ))
            }
            _items.value = loadedItems

            val loadedCols = mutableListOf<Collection>()
            val colsArr = root.optJSONArray("collections") ?: JSONArray()
            for (i in 0 until colsArr.length()) {
                val o = colsArr.getJSONObject(i)
                val ids = mutableListOf<String>()
                val idsArr = o.optJSONArray("trackIds") ?: JSONArray()
                for (j in 0 until idsArr.length()) ids.add(idsArr.getString(j))
                loadedCols.add(Collection(
                    id = o.getString("id"),
                    name = o.optString("name", "收藏夹"),
                    trackIds = ids,
                    createdAt = o.optLong("createdAt", 0L),
                ))
            }
            _collections.value = loadedCols
        } catch (e: Exception) {
            // 首次启动或文件损坏：从空库开始
            e.printStackTrace()
        }
    }
}
