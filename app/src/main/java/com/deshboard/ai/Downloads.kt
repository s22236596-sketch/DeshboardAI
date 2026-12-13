package com.deshboard.ai

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import com.deshboard.ai.web.Hub
import com.deshboard.ai.web.Transfers
import com.deshboard.ai.web.Urls

/** One running download: either copied by the app itself or handed to Android's DownloadManager ([dmId] >= 0). */
internal data class Dl(val url: String, val name: String, val done: Long, val total: Long, val dmId: Long = -1L)

internal object DownloadCenter {
    private const val ACTIVE = DownloadManager.STATUS_PENDING or DownloadManager.STATUS_RUNNING or DownloadManager.STATUS_PAUSED

    private fun dm(ctx: Context) = ctx.getSystemService(DownloadManager::class.java)

    private fun Cursor.str(c: String) = getString(getColumnIndexOrThrow(c)) ?: ""
    private fun Cursor.num(c: String) = getLong(getColumnIndexOrThrow(c))

    fun list(ctx: Context): List<Dl> {
        val out = Transfers.active().map { Dl(it.url, it.name, it.done, it.total) }.toMutableList()
        try {
            dm(ctx).query(DownloadManager.Query().setFilterByStatus(ACTIVE)).use { c ->
                while (c.moveToNext()) out.add(
                    Dl(
                        c.str(DownloadManager.COLUMN_URI), c.str(DownloadManager.COLUMN_TITLE).ifBlank { "file" },
                        c.num(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR), c.num(DownloadManager.COLUMN_TOTAL_SIZE_BYTES),
                        c.num(DownloadManager.COLUMN_ID)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    /** DownloadManager also deletes the half file; the app's own copy loop does the same when it sees the flag. */
    fun cancel(ctx: Context, d: Dl) {
        if (d.dmId >= 0) {
            try { dm(ctx).remove(d.dmId) } catch (_: Exception) { }
        } else Transfers.cancel(d.url)
    }

    fun matches(d: Dl, url: String): Boolean = d.url == url || d.url == Urls.clean(url)?.let { Hub.direct(it) }

    fun cancelAll(ctx: Context): List<String> = list(ctx).map { cancel(ctx, it); it.name }

    /** What became of a big download that was handed to Android. */
    fun result(ctx: Context, url: String): String {
        try {
            dm(ctx).query(DownloadManager.Query()).use { c ->
                while (c.moveToNext()) {
                    if (c.str(DownloadManager.COLUMN_URI) != url) continue
                    return when (c.num(DownloadManager.COLUMN_STATUS).toInt()) {
                        DownloadManager.STATUS_SUCCESSFUL -> "Poori ho gayi: Downloads/DeshboardAI/" + c.str(DownloadManager.COLUMN_TITLE)
                        DownloadManager.STATUS_FAILED -> "Download fail ho gaya"
                        else -> "Download chal raha hai"
                    }
                }
            }
        } catch (_: Exception) {
            return "Download ka status nahi mila"
        }
        return "Download cancel ho gaya ya hata diya gaya"
    }
}
