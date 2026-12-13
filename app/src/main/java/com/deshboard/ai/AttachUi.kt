package com.deshboard.ai

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.util.LruCache
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.deshboard.ai.web.Att
import com.deshboard.ai.web.AttKind
import com.deshboard.ai.web.Atts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val localPics = object : LruCache<String, ImageBitmap>(16 shl 20) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}

@Composable
private fun FileImage(path: String, modifier: Modifier, scale: ContentScale = ContentScale.Crop) {
    val bmp by produceState<ImageBitmap?>(localPics.get(path), path) {
        if (value == null) value = withContext(Dispatchers.IO) {
            try { BitmapFactory.decodeFile(path)?.asImageBitmap()?.also { localPics.put(path, it) } } catch (_: Throwable) { null }
        }
    }
    val b = bmp
    if (b != null) Image(b, null, modifier, contentScale = scale) else Box(modifier.background(Dsh.altBg))
}

private fun badge(a: Att): String = a.name.substringAfterLast('.', "").take(4).uppercase().ifBlank { "FILE" }

/** Square preview: picture, video frame with a play mark, or a file type badge with its name. */
@Composable
internal fun AttSquare(a: Att, side: Dp, onClick: () -> Unit, more: Int = 0) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(side).clip(shape).background(Dsh.altBg).border(1.dp, Dsh.divider, shape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (a.thumb.isNotEmpty()) FileImage(a.thumb, Modifier.fillMaxSize())
        else Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(5.dp)) {
            Text(badge(a), color = Dsh.accentText, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            Text(a.name, color = Dsh.text, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 12.sp)
        }
        if (a.kind == AttKind.VIDEO) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(Color(0x99000000)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PlayArrow, "Video", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Text(Atts.duration(a.durationMs), color = Color.White, fontSize = 10.sp,
                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).background(Color(0x99000000), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp))
        }
        if (a.kind == AttKind.PDF && a.thumb.isNotEmpty()) {
            Text("PDF", color = Color.White, fontSize = 10.sp,
                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).background(Color(0xCCD8453B), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp))
        }
        if (more > 0) Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
            Text("+$more", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** A preview in the message box, with its remove button. */
@Composable
internal fun TrayTile(a: Att, onClick: () -> Unit, onRemove: () -> Unit) {
    Box {
        AttSquare(a, 76.dp, onClick)
        Box(
            Modifier.align(Alignment.TopEnd).padding(3.dp).size(22.dp).clip(CircleShape).background(Color(0xB3000000)).clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.Close, "Hatao ${a.name}", tint = Color.White, modifier = Modifier.size(14.dp)) }
    }
}

/**
 * Attachments of a sent message, right aligned: one picture large, 2-4 in two columns, 5+ in three with "+N",
 * other files as cards.
 */
@Composable
internal fun SentAttachments(atts: List<Att>, onOpen: (Int) -> Unit) {
    if (atts.isEmpty()) return
    val pictures = atts.withIndex().filter { it.value.thumb.isNotEmpty() }
    val files = atts.withIndex().filter { it.value.thumb.isEmpty() }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (pictures.size == 1) AttSquare(pictures[0].value, 210.dp, { onOpen(pictures[0].index) })
        else if (pictures.isNotEmpty()) {
            val cols = if (pictures.size <= 4) 2 else 3
            val side = if (cols == 2) 118.dp else 86.dp
            val shown = pictures.take(if (cols == 2) 4 else 6)
            shown.chunked(cols).forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEachIndexed { c, p ->
                        val last = r * cols + c == shown.size - 1
                        AttSquare(p.value, side, { onOpen(p.index) }, if (last) pictures.size - shown.size else 0)
                    }
                }
            }
        }
        files.forEach { (i, a) ->
            val shape = RoundedCornerShape(14.dp)
            Row(
                Modifier.widthIn(max = 280.dp).clip(shape).background(Dsh.card).border(1.dp, Dsh.divider, shape)
                    .clickable { onOpen(i) }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Dsh.softOrange), contentAlignment = Alignment.Center) {
                    Text(badge(a), color = Dsh.accentText, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(a.name, color = Dsh.text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(Atts.size(a.size), color = Dsh.hint, fontSize = 11.5.sp)
                }
            }
        }
    }
}

private fun openFile(ctx: Context, a: Att) {
    try {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", File(a.path))
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, a.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    } catch (_: Exception) {
        Toast.makeText(ctx, "Ise kholne wali app nahi mili", Toast.LENGTH_SHORT).show()
    }
}

/** Full screen preview: swipe between files; pictures and PDF pages are shown, text files show what was read. */
@Composable
internal fun AttViewer(atts: List<Att>, start: Int, onClose: () -> Unit) {
    if (atts.isEmpty()) return
    val ctx = LocalContext.current
    val pager = rememberPagerState(initialPage = start.coerceIn(0, atts.size - 1)) { atts.size }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xF5000000))) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { p ->
                val a = atts[p]
                Box(Modifier.fillMaxSize().systemBarsPadding().padding(top = 56.dp, bottom = 72.dp), contentAlignment = Alignment.Center) {
                    when {
                        a.kind == AttKind.IMAGE -> FileImage(a.frames.firstOrNull() ?: a.thumb, Modifier.fillMaxSize(), ContentScale.Fit)
                        a.kind == AttKind.PDF && a.frames.isNotEmpty() -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            a.frames.forEach { FileImage(it, Modifier.fillMaxWidth().aspectRatio(0.71f).padding(6.dp), ContentScale.Fit) }
                        }
                        a.thumb.isNotEmpty() -> FileImage(a.thumb, Modifier.fillMaxSize(), ContentScale.Fit)
                        a.text.isNotBlank() -> Text(
                            a.text.take(6000), color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
                        )
                        else -> Text(a.name, color = Color.White, fontSize = 18.sp, modifier = Modifier.padding(24.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0x55FFFFFF)).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Close, "Close", tint = Color.White)
                }
                Text(atts[pager.currentPage].name, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                Text("${pager.currentPage + 1} / ${atts.size}", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(end = 8.dp))
            }
            val cur = atts[pager.currentPage]
            Box(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp).clip(RoundedCornerShape(22.dp))
                    .background(Color(0x40FFFFFF)).clickable { openFile(ctx, cur) }.padding(horizontal = 22.dp, vertical = 11.dp)
            ) {
                Text(if (cur.kind == AttKind.VIDEO) "Video chalao" else "Dusri app me kholo", color = Color.White, fontSize = 14.sp)
            }
        }
    }
}
