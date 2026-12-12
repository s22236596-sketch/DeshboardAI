package com.deshboard.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ModuleInfo(
    val id: String,
    val name: String,
    val fileName: String,
    val bytes: Long,
    val addedAt: Long,
    val lastUsed: Long = 0L
)

/** [extra] is optional JSON from web tools (sources, images, downloads, steps); empty for normal messages. */
data class Msg(val id: String, val text: String, val fromUser: Boolean, val time: Long, val extra: String = "")

data class Chat(val id: String, val title: String, val updated: Long, val msgs: List<Msg>)

fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(12)

fun nowMs(): Long = System.currentTimeMillis()

fun fmtTime(ms: Long): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ms))

fun fmtDate(ms: Long): String = SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(ms))

fun fmtSize(b: Long): String = when {
    // Decimal units (1 GB = 1,000,000,000 bytes) so the size matches what the phone's file manager shows.
    b >= 1_000_000_000L -> String.format(Locale.US, "%.2f GB", b / 1e9)
    b >= 1_000_000L -> String.format(Locale.US, "%.0f MB", b / 1e6)
    else -> String.format(Locale.US, "%.0f KB", b / 1e3)
}

/** Simple on-device persistence: SharedPreferences for settings, JSON files for modules and chats. */
class Store(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("deshboard", Context.MODE_PRIVATE)
    /** Separate file so backup rules can exclude the API key. */
    private val secrets = ctx.getSharedPreferences("secrets", Context.MODE_PRIVATE)
    val modulesDir: File = File(ctx.filesDir, "modules").also { it.mkdirs() }
    private val modulesFile = File(ctx.filesDir, "modules.json")
    private val chatsFile = File(ctx.filesDir, "chats.json")

    private companion object {
        /** One writer, in order: two saves at once could damage the file and lose all chats. */
        val writer: java.util.concurrent.ExecutorService = java.util.concurrent.Executors.newSingleThreadExecutor()
        val fileLock = Any()
    }

    fun saveChatsAsync(list: List<Chat>) = writer.execute { try { saveChats(list) } catch (_: Exception) { } }
    fun saveModulesAsync(list: List<ModuleInfo>) = writer.execute { try { saveModules(list) } catch (_: Exception) { } }

    fun str(key: String, def: String): String = prefs.getString(key, def) ?: def
    fun bool(key: String, def: Boolean): Boolean = prefs.getBoolean(key, def)
    fun putStr(key: String, v: String) = prefs.edit().putString(key, v).apply()
    fun putBool(key: String, v: Boolean) = prefs.edit().putBoolean(key, v).apply()

    fun tavilyKey(): String = secrets.getString("tavily", "") ?: ""
    fun putTavilyKey(v: String) = secrets.edit().putString("tavily", v.trim()).apply()

    private fun writeAtomic(file: File, text: String) = synchronized(fileLock) {
        val tmp = File(file.path + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) {
            file.writeText(text)
            tmp.delete()
        }
    }

    fun loadModules(): List<ModuleInfo> = try {
        if (!modulesFile.exists()) emptyList() else {
            val arr = JSONArray(modulesFile.readText())
            (0 until arr.length()).map { arr.getJSONObject(it) }.map {
                ModuleInfo(
                    id = it.getString("id"),
                    name = it.getString("name"),
                    fileName = it.getString("file"),
                    bytes = it.optLong("bytes"),
                    addedAt = it.optLong("added"),
                    lastUsed = it.optLong("used")
                )
            }.filter { File(modulesDir, it.fileName).exists() }
        }
    } catch (_: Exception) {
        emptyList()
    }

    fun saveModules(list: List<ModuleInfo>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("name", it.name).put("file", it.fileName)
                    .put("bytes", it.bytes).put("added", it.addedAt).put("used", it.lastUsed)
            )
        }
        writeAtomic(modulesFile, arr.toString())
    }

    fun loadChats(): List<Chat> = try {
        if (!chatsFile.exists()) emptyList() else {
            val arr = JSONArray(chatsFile.readText())
            (0 until arr.length()).map { arr.getJSONObject(it) }.map { c ->
                val ms = c.getJSONArray("msgs")
                Chat(
                    id = c.getString("id"),
                    title = c.optString("title", "Chat"),
                    updated = c.optLong("updated"),
                    msgs = (0 until ms.length()).map { ms.getJSONObject(it) }.map { m ->
                        Msg(m.getString("id"), m.getString("text"), m.getBoolean("user"), m.optLong("time"), m.optString("extra", ""))
                    }
                )
            }
        }
    } catch (_: Exception) {
        // Keep the unreadable file, or the next save would replace the history for good.
        try { chatsFile.copyTo(File(chatsFile.path + ".bak"), overwrite = true) } catch (_: Exception) { }
        emptyList()
    }

    fun saveChats(list: List<Chat>) {
        val arr = JSONArray()
        list.forEach { c ->
            val ms = JSONArray()
            c.msgs.forEach { m ->
                ms.put(JSONObject().put("id", m.id).put("text", m.text).put("user", m.fromUser).put("time", m.time).apply { if (m.extra.isNotEmpty()) put("extra", m.extra) })
            }
            arr.put(JSONObject().put("id", c.id).put("title", c.title).put("updated", c.updated).put("msgs", ms))
        }
        writeAtomic(chatsFile, arr.toString())
    }

    fun loadPrompts(): List<String> = try {
        val arr = JSONArray(prefs.getString("prompts", "[]") ?: "[]")
        (0 until arr.length()).map { arr.getString(it) }
    } catch (_: Exception) {
        emptyList()
    }

    fun savePrompts(list: List<String>) {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        prefs.edit().putString("prompts", arr.toString()).apply()
    }
}
