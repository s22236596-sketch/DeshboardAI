package com.deshboard.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.deshboard.ai.web.Att
import com.deshboard.ai.web.AttKind
import com.deshboard.ai.web.Atts
import com.deshboard.ai.web.DocText
import com.deshboard.ai.web.Downloader
import com.deshboard.ai.web.ToolError
import java.io.File
import java.io.FileInputStream

/** Copies a picked file into app storage and prepares what the chat and the model need from it. Call off the UI thread. */
internal object AttachStore {
    const val MAX_FILES = 10
    private const val MAX_COPY = 200L * 1024 * 1024
    private const val MAX_TEXT = 12_000

    fun root(ctx: Context): File = File(ctx.filesDir, "attach")

    fun cameraFile(ctx: Context, ext: String): File =
        File(File(ctx.cacheDir, "camera").also { it.mkdirs() }, "cam_${System.currentTimeMillis()}.$ext")

    fun import(ctx: Context, uri: Uri): Att {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
        var size = -1L
        try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val si = c.getColumnIndex(OpenableColumns.SIZE)
                    if (ni >= 0) name = c.getString(ni) ?: name
                    if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                }
            }
        } catch (_: Exception) {
        }
        if (size > MAX_COPY) throw ToolError("$name 200 MB se badi hai, attach nahi ho sakti.")
        var mime = ctx.contentResolver.getType(uri) ?: ""
        name = Downloader.safeName(name)
        if (!name.contains('.')) MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.let { name = "$name.$it" }
        val ext = DocText.ext(name)
        if (mime.isBlank()) mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        val id = newId()
        val dir = File(root(ctx), id).also { it.mkdirs() }
        try {
            val file = File(dir, name)
            var copied = 0L
            (ctx.contentResolver.openInputStream(uri) ?: throw ToolError("$name khul nahi payi.")).use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        copied += n
                        if (copied > MAX_COPY) throw ToolError("$name 200 MB se badi hai, attach nahi ho sakti.")
                        out.write(buf, 0, n)
                    }
                }
            }
            return describe(id, dir, file, mime, ext)
        } catch (t: Throwable) {
            dir.deleteRecursively()
            throw t
        }
    }

    private fun describe(id: String, dir: File, file: File, mime: String, ext: String): Att {
        val base = Att(id, file.name, AttKind.OTHER, file.path, file.length(), mime)
        return try {
            when {
                mime.startsWith("image/") && "svg" !in mime -> image(base, dir, file)
                mime.startsWith("video/") -> video(base, dir, file)
                ext == "pdf" || mime == "application/pdf" -> pdf(base, dir, file)
                ext == "zip" || ext == "jar" -> base.copy(kind = AttKind.ZIP, text = FileInputStream(file).use { DocText.zip(it, MAX_TEXT) })
                ext == "docx" || ext == "xlsx" || ext == "pptx" ->
                    base.copy(kind = AttKind.DOC, text = FileInputStream(file).use { DocText.office(it, ext, MAX_TEXT) })
                else -> {
                    val head = FileInputStream(file).use { DocText.readUpTo(it, MAX_TEXT * 3) }
                    if (ext in DocText.TEXT_EXT || mime.startsWith("text/") || (head.isNotEmpty() && DocText.looksText(head))) {
                        base.copy(kind = AttKind.TEXT, text = String(head, Charsets.UTF_8).take(MAX_TEXT))
                    } else base
                }
            }
        } catch (_: Exception) {
            base // A broken file is still attached; the model is told only its name.
        } catch (_: OutOfMemoryError) {
            base
        }
    }

    private fun decode(file: File, maxPx: Int): Bitmap? = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val big = maxOf(info.size.width, info.size.height)
            if (big > maxPx) d.setTargetSize((info.size.width * maxPx / big).coerceAtLeast(1), (info.size.height * maxPx / big).coerceAtLeast(1))
        }
    } else {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, o)
        var sample = 1
        while (maxOf(o.outWidth, o.outHeight) / sample > maxPx) sample *= 2
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun jpeg(src: Bitmap, out: File, maxPx: Int): String {
        val big = maxOf(src.width, src.height)
        val scaled = if (big > maxPx) Bitmap.createScaledBitmap(src, (src.width * maxPx / big).coerceAtLeast(1), (src.height * maxPx / big).coerceAtLeast(1), true) else src
        val flat = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        Canvas(flat).apply { drawColor(Color.WHITE); drawBitmap(scaled, 0f, 0f, null) }
        out.outputStream().use { flat.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        return out.path
    }

    private fun image(a: Att, dir: File, file: File): Att {
        val bmp = decode(file, 1024) ?: return a
        val model = jpeg(bmp, File(dir, "model.jpg"), 1024)
        return a.copy(kind = AttKind.IMAGE, frames = listOf(model), thumb = jpeg(bmp, File(dir, "thumb.jpg"), 480))
    }

    private fun video(a: Att, dir: File, file: File): Att {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(file.path)
            val ms = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val frames = ArrayList<String>()
            var thumb = ""
            for ((i, part) in listOf(0.08, 0.35, 0.62, 0.9).withIndex()) {
                val f = r.getFrameAtTime((ms * part * 1000).toLong(), MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                frames.add(jpeg(f, File(dir, "frame$i.jpg"), 768))
                if (thumb.isEmpty()) thumb = jpeg(f, File(dir, "thumb.jpg"), 480)
            }
            return a.copy(kind = AttKind.VIDEO, frames = frames, thumb = thumb, durationMs = ms)
        } finally {
            r.release()
        }
    }

    private fun pdf(a: Att, dir: File, file: File): Att {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { doc ->
                val frames = ArrayList<String>()
                var thumb = ""
                for (i in 0 until minOf(3, doc.pageCount)) {
                    doc.openPage(i).use { page ->
                        val w = 1000
                        val h = (w.toLong() * page.height / page.width.coerceAtLeast(1)).toInt().coerceIn(1, 2000)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        frames.add(jpeg(bmp, File(dir, "page$i.jpg"), 1024))
                        if (i == 0) thumb = jpeg(bmp, File(dir, "thumb.jpg"), 480)
                    }
                }
                return a.copy(kind = AttKind.PDF, frames = frames, thumb = thumb, pages = doc.pageCount)
            }
        }
    }

    fun delete(ctx: Context, list: List<Att>) = list.forEach { File(root(ctx), it.id).deleteRecursively() }

    /** Removes folders no saved message points at (unsent or edited-away files). Young ones are kept. */
    fun prune(ctx: Context, used: Set<String>) {
        val old = System.currentTimeMillis() - 24 * 3600_000L
        root(ctx).listFiles()?.forEach { if (it.name !in used && it.lastModified() < old) it.deleteRecursively() }
        File(ctx.cacheDir, "camera").listFiles()?.forEach { if (it.lastModified() < old) it.delete() }
    }

    fun ids(json: String): List<String> = Atts.parse(json).map { it.id }
}
