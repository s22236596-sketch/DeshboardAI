package com.deshboard.ai.web

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import java.io.File
import java.net.URLDecoder

/** Saves a file from the web into the phone's Downloads folder (no storage permission needed on Android 10+). */
object Downloader {
    const val MAX_BYTES = 300L * 1024 * 1024
    private const val SUBDIR = "DeshboardAI"

    fun safeName(raw: String): String {
        val n = raw.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]"), "_").trim().trim('.').take(120)
        return n.ifBlank { "download" }
    }

    /** Best file name from Content-Disposition, then the url path, then the mime type. */
    fun nameFor(disposition: String?, url: String, mime: String): String {
        var name: String? = null
        if (!disposition.isNullOrBlank()) {
            Regex("filename\\*\\s*=\\s*[^']*''([^;]+)", RegexOption.IGNORE_CASE).find(disposition)?.groupValues?.get(1)?.let {
                name = try { URLDecoder.decode(it.trim(), "UTF-8") } catch (_: Exception) { it }
            }
            if (name == null) {
                name = Regex("filename\\s*=\\s*\"?([^\";]+)\"?", RegexOption.IGNORE_CASE).find(disposition)?.groupValues?.get(1)?.trim()
            }
        }
        if (name.isNullOrBlank()) name = Urls.fileName(url)
        var out = safeName(name ?: "")
        if (!out.contains('.') || out.endsWith(".")) {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime.substringBefore(';').trim())
            if (!ext.isNullOrBlank()) out = out.trimEnd('.') + "." + ext
        }
        return out
    }

    fun mimeFor(name: String, served: String): String {
        val s = served.substringBefore(';').trim().lowercase()
        if (s.isNotEmpty() && s != "application/octet-stream" && s != "binary/octet-stream") return s
        val ext = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    /**
     * Streams [url] to Downloads/DeshboardAI. Throws [ToolError] with a user-friendly message on any problem
     * (private address, too big, HTML page instead of a file, network error).
     */
    fun save(ctx: Context, url: String, http: Http = Http(), onProgress: (done: Long, total: Long) -> Unit = { _, _ -> }): DownloadItem {
        val clean = Urls.clean(url)?.let { Hub.direct(it) } ?: throw ToolError("Download link sahi nahi hai.")
        val t = Transfers.begin(clean, Urls.fileName(clean).ifBlank { Urls.host(clean) })
        fun stopIfCancelled() { if (t.cancelled) throw ToolError(Transfers.CANCELLED) }
        return try { http.stream(clean, timeoutMs = 25_000) { meta, body ->
            stopIfCancelled()
            if (meta.mime == "text/html" || meta.mime == "application/xhtml+xml") {
                throw ToolError("Ye link file nahi, ek web page hai. Page me se asli download link dhundna padega.")
            }
            val name = nameFor(meta.disposition, meta.url, meta.mime)
            t.name = name
            t.total = meta.length
            if (meta.length > MAX_BYTES) return@stream background(ctx, clean, name, meta.length)
            val mime = mimeFor(name, meta.mime)
            var written = 0L
            val buf = ByteArray(64 * 1024)
            var lastReport = 0L
            fun pump(out: java.io.OutputStream) {
                while (true) {
                    stopIfCancelled()
                    val n = body.read(buf)
                    if (n < 0) break
                    written += n
                    if (written > MAX_BYTES) throw ToolError("File ${MAX_BYTES / (1024 * 1024)} MB ki limit se badi nikli, rok diya.")
                    out.write(buf, 0, n)
                    t.done = written
                    if (written - lastReport > 256 * 1024) {
                        lastReport = written
                        onProgress(written, meta.length)
                    }
                    if (Thread.currentThread().isInterrupted) throw ToolError("Download rok diya gaya.")
                }
                out.flush()
                if (written == 0L) throw ToolError("Server ne khaali file di, save nahi ki.")
                if (meta.length > 0 && written < meta.length) throw ToolError("Download adhura reh gaya. Dobara try karo.")
            }
            val ext = name.substringAfterLast('.', "").lowercase()
            val shown: String
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + SUBDIR)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = ctx.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw ToolError("Downloads folder me file nahi ban payi.")
                try {
                    (resolver.openOutputStream(uri) ?: throw ToolError("File likhne ke liye khul nahi payi.")).use { pump(it) }
                    val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    resolver.update(uri, done, null, null)
                } catch (t: Throwable) {
                    try { resolver.delete(uri, null, null) } catch (_: Throwable) { }
                    throw t
                }
                shown = "Downloads/$SUBDIR/$name"
            } else {
                val dir = File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), SUBDIR).also { it.mkdirs() }
                var target = File(dir, name)
                var k = 1
                while (target.exists()) {
                    target = File(dir, name.substringBeforeLast('.', name) + " ($k)" + if (name.contains('.')) "." + name.substringAfterLast('.') else "")
                    k++
                }
                try {
                    target.outputStream().use { pump(it) }
                } catch (t: Throwable) {
                    target.delete()
                    throw t
                }
                shown = target.absolutePath
            }
            onProgress(written, written)
            DownloadItem(name, clean, ext, written, Urls.host(clean), shown)
        } } catch (e: Exception) {
            // A cancel can surface as a network error; report it as what it was.
            if (t.cancelled) throw ToolError(Transfers.CANCELLED)
            throw e
        } finally {
            Transfers.end(t)
        }
    }

    const val RUNNING = "\u23f3 "

    /** Too big to copy inside the chat: Android downloads it with its own notification and can resume it. */
    private fun background(ctx: Context, url: String, name: String, size: Long): DownloadItem {
        val dm = ctx.getSystemService(android.app.DownloadManager::class.java)
        val active = android.app.DownloadManager.STATUS_PENDING or android.app.DownloadManager.STATUS_RUNNING or android.app.DownloadManager.STATUS_PAUSED
        var running = false
        dm.query(android.app.DownloadManager.Query().setFilterByStatus(active)).use { c ->
            while (c.moveToNext()) if (c.getString(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_URI)) == url) running = true
        }
        if (!running) dm.enqueue(
            android.app.DownloadManager.Request(android.net.Uri.parse(url)).setTitle(name)
                .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "$SUBDIR/$name")
        )
        return DownloadItem(name, url, name.substringAfterLast('.', "").lowercase(), size, Urls.host(url),
            RUNNING + "Download chal raha hai: Downloads/$SUBDIR/$name")
    }

    /** Saves model-written text as a real file and returns the line to show in the chat. */
    fun saveReply(ctx: Context, request: String, block: MakeFile.Block): String = try {
        var name = safeName(MakeFile.name(request, block.lang))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = ctx.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mimeFor(name, ""))
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + SUBDIR)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw ToolError("file nahi ban payi")
            (resolver.openOutputStream(uri) ?: throw ToolError("file khul nahi payi")).use { it.write(block.body.toByteArray()) }
            resolver.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) name = it.getString(0) }
            name = "Downloads/$SUBDIR/$name"
        } else {
            val dir = File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), SUBDIR).also { it.mkdirs() }
            name = File(dir, name).also { it.writeText(block.body) }.absolutePath
        }
        "📄 File save ho gayi: $name" + if (block.complete) "" else "\n(Jawab beech me ruka tha, file adhuri ho sakti hai.)"
    } catch (t: Throwable) {
        "File save nahi ho payi: ${t.message}"
    }
}
