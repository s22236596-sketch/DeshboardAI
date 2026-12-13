package com.deshboard.ai

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.deshboard.ai.web.DownloadItem
import com.deshboard.ai.web.Downloader
import com.deshboard.ai.web.Evidence
import com.deshboard.ai.web.Http
import com.deshboard.ai.web.ImageRules
import com.deshboard.ai.web.Source
import com.deshboard.ai.web.Step
import com.deshboard.ai.web.Urls
import com.deshboard.ai.web.WebImage
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.deshboard.ai.web.Att
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Locale

// ------------------------------------------------------------------------------------------------
// Shared actions (opening links, tap-to-download) so the message list does not need extra parameters.

/** Progress of one tap-to-download. [total] <= 0 means unknown size; [error] non-empty means it failed. */
internal class DlState(val done: Long = 0, val total: Long = 0, val error: String = "")

internal class WebActions(
    val openUrl: (String) -> Unit,
    val download: (msgId: String, item: DownloadItem) -> Unit,
    val states: Map<String, DlState>,
    val cancel: (String) -> Unit = {},
    val openAtt: (List<Att>, Int) -> Unit = { _, _ -> }
)

internal val LocalWebActions = staticCompositionLocalOf { WebActions({}, { _, _ -> }, emptyMap()) }

// ------------------------------------------------------------------------------------------------
// Image loading (no extra library: guarded HTTP + down-sampled decode + small LRU cache).

internal object Pics {
    private val cache = object : LruCache<String, ImageBitmap>(minOf(32L shl 20, Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }
    /** Links that can never work (404, blocked, not a picture). A slow network is not remembered. */
    private val dead = HashSet<String>()
    private val http = Http()
    /** A few at a time: the model already uses most of the RAM. */
    private val slots = Semaphore(3)

    fun peek(url: String): ImageBitmap? = synchronized(cache) { cache.get(url) }

    fun hasFailed(url: String): Boolean = synchronized(dead) { url in dead }

    fun clear() = synchronized(cache) { cache.evictAll() }

    private fun giveUp(url: String): ImageBitmap? {
        synchronized(dead) { dead.add(url) }
        return null
    }

    suspend fun load(url: String, maxPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        peek(url)?.let { return@withContext it }
        if (hasFailed(url)) return@withContext null
        slots.withPermit { fetch(url, maxPx) }
    }

    private suspend fun fetch(url: String, maxPx: Int): ImageBitmap? {
        // Many sites refuse a picture request that does not come from their own page.
        val origin = Regex("^https?://[^/]+", RegexOption.IGNORE_CASE).find(url)?.value?.plus("/")
        for (attempt in 0..1) {
            try {
                val r = http.get(url, maxBytes = 12_000_000, timeoutMs = 12_000, accept = "image/avif,image/webp,image/png,image/jpeg,image/*;q=0.8", referer = origin)
                if (r.code in 400..499 && r.code != 408 && r.code != 429) return giveUp(url)
                if (!r.ok) error("http ${r.code}")
                if (r.bytes.isEmpty() || r.truncated || r.mime.startsWith("text/") || "svg" in r.mime) return giveUp(url)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(r.bytes, 0, r.bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return giveUp(url)
                val opts = BitmapFactory.Options().apply { inSampleSize = ImageRules.sampleFor(bounds.outWidth, bounds.outHeight, maxPx) }
                val bmp = BitmapFactory.decodeByteArray(r.bytes, 0, r.bytes.size, opts) ?: return giveUp(url)
                val ib = bmp.asImageBitmap()
                synchronized(cache) { cache.put(url, ib) }
                return ib
            } catch (c: CancellationException) {
                throw c
            } catch (_: OutOfMemoryError) {
                clear()
                return null
            } catch (_: Throwable) {
                if (attempt == 0) delay(600)
            }
        }
        return null
    }
}

@Composable
private fun Shimmer(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "shimmer")
    val a by t.animateFloat(0.45f, 0.9f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "shimmer-a")
    Box(modifier.background(Dsh.altBg.copy(alpha = a)))
}

/** Loads [url] asynchronously; shimmer while loading, soft fade-in when ready, quiet fallback when it fails. */
@Composable
internal fun RemoteImage(
    url: String,
    modifier: Modifier = Modifier,
    scale: ContentScale = ContentScale.Crop,
    maxPx: Int = 640,
    fallbackLetter: String? = null,
    onFail: () -> Unit = {}
) {
    var bmp by remember(url) { mutableStateOf(Pics.peek(url)) }
    var failed by remember(url) { mutableStateOf(Pics.hasFailed(url)) }
    LaunchedEffect(url) {
        if (bmp == null && !failed) {
            val b = Pics.load(url, maxPx)
            if (b != null) bmp = b else failed = true
        }
        if (failed) onFail()
    }
    Crossfade(targetState = bmp to failed, animationSpec = tween(260), modifier = modifier, label = "remote-image") { (picture, broken) ->
        when {
            picture != null -> Image(bitmap = picture, contentDescription = null, contentScale = scale, modifier = Modifier.fillMaxSize())
            broken -> Box(Modifier.fillMaxSize().background(if (fallbackLetter == null) Dsh.altBg else letterColor(fallbackLetter)), contentAlignment = Alignment.Center) {
                if (fallbackLetter != null) {
                    Text(fallbackLetter.take(1).uppercase(Locale.ROOT), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Outlined.BrokenImage, null, tint = Dsh.hint, modifier = Modifier.size(22.dp))
                }
            }
            else -> Shimmer(Modifier.fillMaxSize())
        }
    }
}

private fun letterColor(seed: String): Color {
    val palette = listOf(0xFFE57A44, 0xFF4F8BDB, 0xFF3FA37A, 0xFF9A6FD1, 0xFFD6558B, 0xFF8A8F98, 0xFFC99A2E)
    return Color(palette[(seed.hashCode() and 0x7fffffff) % palette.size])
}

/** Round site logo. Uses Google's favicon service; falls back to a coloured letter. */
@Composable
internal fun Favicon(host: String, size: Dp = 18.dp, ring: Boolean = false) {
    val url = remember(host) { "https://www.google.com/s2/favicons?domain=$host&sz=64" }
    Box(
        Modifier.size(size).clip(CircleShape).background(Dsh.white)
            .then(if (ring) Modifier.border(1.5.dp, Dsh.bg, CircleShape) else Modifier)
    ) {
        RemoteImage(url, Modifier.fillMaxSize(), ContentScale.Fit, 64, fallbackLetter = host.removePrefix("www.").ifBlank { "?" })
    }
}

// ------------------------------------------------------------------------------------------------
// "Searching the web…" panel + sources

private fun stepIcon(kind: String): ImageVector = when (kind) {
    "search" -> Icons.Filled.Search
    "read" -> Icons.Outlined.Language
    "find" -> Icons.Outlined.FindInPage
    "links" -> Icons.Outlined.Link
    "images" -> Icons.Outlined.Image
    "files", "download" -> Icons.Outlined.FolderOpen
    "calc" -> Icons.Outlined.Calculate
    else -> Icons.Outlined.AccessTime
}

@Composable
internal fun ActivityPanel(msgId: String, ev: Evidence.View, running: Boolean) {
    if (ev.steps.isEmpty() && ev.sources.isEmpty()) return
    val actions = LocalWebActions.current
    var userOpen by rememberSaveable(msgId) { mutableStateOf(false) }
    val open = running || userOpen
    val arrow by animateFloatAsState(if (open) 180f else 0f, tween(200), label = "arrow")
    val current = ev.steps.lastOrNull { !it.done }
    val title = when {
        running && current != null -> current.label
        running -> "Soch raha hai…"
        ev.steps.any { it.kind == "search" || it.kind == "read" } -> "Web par search kiya"
        else -> "${ev.steps.size} step${if (ev.steps.size == 1) "" else "s"} poore hue"
    }
    Column(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp))
            .then(if (open) Modifier.background(Dsh.altBg).border(1.dp, Dsh.divider, RoundedCornerShape(14.dp)) else Modifier)
            .animateContentSize(tween(220))
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = !running) { userOpen = !userOpen }.padding(horizontal = if (open) 12.dp else 0.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (running) {
                CircularProgressIndicator(color = Dsh.orange, strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
            } else {
                Icon(Icons.Filled.Check, null, tint = Dsh.green, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(9.dp))
            Text(title, color = Dsh.secondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (!running) Icon(Icons.Filled.KeyboardArrowDown, null, tint = Dsh.hint, modifier = Modifier.size(20.dp).rotate(arrow))
        }
        AnimatedVisibility(open, enter = expandVertically(tween(200)) + fadeIn(tween(200)), exit = shrinkVertically(tween(160)) + fadeOut(tween(120))) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ev.steps.forEach { StepRow(it) }
            }
        }
    }
}

@Composable
private fun StepRow(s: Step) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(stepIcon(s.kind), null, tint = Dsh.hint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(8.dp))
        Text(s.label, color = Dsh.hint, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(6.dp))
        when {
            !s.done -> CircularProgressIndicator(color = Dsh.orange, strokeWidth = 1.5.dp, modifier = Modifier.size(12.dp))
            s.failed -> Icon(Icons.Filled.Close, null, tint = Dsh.deleteText, modifier = Modifier.size(14.dp))
            else -> Icon(Icons.Filled.Check, null, tint = Dsh.green, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun SourceRow(s: Source, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Dsh.white).border(1.dp, Dsh.divider, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Favicon(s.host, 20.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(s.title, color = Dsh.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
            if (s.snippet.isNotBlank()) Text(s.snippet.trim(), color = Dsh.hint, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${s.host}  ·  [${s.n}]", color = Dsh.accentText, fontSize = 11.5.sp, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** ChatGPT-style "Sources" pill with stacked site logos; tap opens a bottom sheet listing every source. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SourcesPill(sources: List<Source>) {
    if (sources.isEmpty()) return
    val actions = LocalWebActions.current
    var open by remember { mutableStateOf(false) }
    val shown = sources.take(3)
    Row(
        Modifier.padding(top = 10.dp).height(30.dp).clip(RoundedCornerShape(15.dp)).background(Dsh.altBg)
            .border(1.dp, Dsh.divider, RoundedCornerShape(15.dp)).clickable { open = true }.padding(start = 8.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width((16 + 11 * (shown.size - 1)).dp).height(16.dp)) {
            shown.forEachIndexed { i, s -> Box(Modifier.offset(x = (11 * i).dp)) { Favicon(s.host, 16.dp, ring = true) } }
        }
        Spacer(Modifier.width(8.dp))
        Text("Sources", color = Dsh.secondary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
    }
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }, containerColor = Dsh.bg) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Sources", color = Dsh.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 4.dp))
                sources.forEach { s -> SourceRow(s) { actions.openUrl(s.url) } }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Images: single / pair / bento, tap for full-screen viewer

@Composable
internal fun ImageGallery(images: List<WebImage>) {
    if (images.isEmpty()) return
    var viewer by remember { mutableStateOf<Pair<List<WebImage>, Int>?>(null) }
    val bad = remember { mutableStateListOf<String>() }
    val shown = images.filter { it.url !in bad && !Pics.hasFailed(it.url) }
    if (shown.isEmpty()) {
        Text("Images load nahi ho payi (site ne block kiya ya link band hai).", color = Dsh.hint, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
        return
    }
    val shape = RoundedCornerShape(14.dp)
    @Composable
    fun cell(i: Int, mod: Modifier, extra: Int = 0) {
        val url = shown[i].url
        Box(mod.clip(shape).clickable { viewer = shown to i }) {
            RemoteImage(url, Modifier.fillMaxSize(), maxPx = 640, onFail = { if (url !in bad) bad.add(url) })
            if (extra > 0) {
                Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
                    Text("+$extra", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        when {
            shown.size == 1 -> cell(0, Modifier.widthIn(max = 300.dp).fillMaxWidth().height(170.dp))
            shown.size == 2 -> Row(Modifier.fillMaxWidth().height(125.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                cell(0, Modifier.weight(1f).fillMaxHeight())
                cell(1, Modifier.weight(1f).fillMaxHeight())
            }
            else -> Row(Modifier.fillMaxWidth().height(160.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                cell(0, Modifier.weight(1.25f).fillMaxHeight())
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    cell(1, Modifier.weight(1f).fillMaxWidth())
                    cell(2, Modifier.weight(1f).fillMaxWidth(), extra = shown.size - 3)
                }
            }
        }
        val first = shown.first()
        if (first.desc.isNotBlank() && shown.size == 1) {
            Text(first.desc, color = Dsh.hint, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
        }
    }
    viewer?.let { (list, at) -> ImageViewer(list, at) { viewer = null } }
}

@Composable
private fun ImageViewer(images: List<WebImage>, start: Int, onClose: () -> Unit) {
    val actions = LocalWebActions.current
    val pager = rememberPagerState(initialPage = start.coerceIn(0, images.size - 1)) { images.size }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xF2000000))) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                ZoomImage(images[page].url)
            }
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0x55FFFFFF)).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Close, "Close", tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.weight(1f))
                Text("${pager.currentPage + 1} / ${images.size}", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(end = 12.dp))
            }
            val img = images[pager.currentPage]
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                if (img.desc.isNotBlank()) {
                    Text(img.desc, color = Color.White, fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 19.sp)
                    Spacer(Modifier.height(8.dp))
                }
                val target = img.page.ifBlank { img.url }
                Row(
                    Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0x40FFFFFF)).clickable { actions.openUrl(target) }.padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Favicon(Urls.host(target), 20.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Source: ${Urls.host(target)}", color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }
}

/** Double-tap zooms in/out; once zoomed you can pinch and drag. At normal size swipes go to the pager. */
@Composable
private fun ZoomImage(url: String) {
    var scale by remember(url) { mutableFloatStateOf(1f) }
    var offset by remember(url) { mutableStateOf(Offset.Zero) }
    val base = Modifier.fillMaxSize()
        .pointerInput(url) {
            detectTapGestures(onDoubleTap = {
                if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f
            })
        }
    val zoomable = if (scale > 1f) base.pointerInput(url) {
        detectTransformGestures { _, pan, zoom, _ ->
            scale = (scale * zoom).coerceIn(1f, 5f)
            offset = if (scale <= 1f) Offset.Zero else offset + pan
        }
    } else base
    Box(zoomable.graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y }, contentAlignment = Alignment.Center) {
        RemoteImage(url, Modifier.fillMaxSize(), ContentScale.Fit, maxPx = 1600)
    }
}

// ------------------------------------------------------------------------------------------------
// Download cards

private fun extColor(ext: String): Color = when (ext.lowercase()) {
    "pdf" -> Color(0xFFD8453B)
    "apk", "xapk", "apks", "aab" -> Color(0xFF2E9E62)
    "zip", "rar", "7z", "tar", "gz", "tgz" -> Color(0xFFC9892A)
    "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "csv", "epub", "mobi", "azw3" -> Color(0xFF3F78D6)
    "mp3", "wav", "flac", "aac", "m4a", "ogg", "mp4", "mkv", "webm", "avi", "mov", "3gp" -> Color(0xFF8A52C9)
    "exe", "msi", "dmg", "deb", "rpm", "iso", "jar" -> Color(0xFF5F6B7A)
    else -> Color(0xFF8A8F98)
}

private fun sizeText(b: Long): String = when {
    b <= 0 -> ""
    b >= 1L shl 20 -> String.format(Locale.US, "%.1f MB", b / 1048576.0)
    else -> String.format(Locale.US, "%.0f KB", b / 1024.0)
}

@Composable
internal fun DownloadCards(msgId: String, items: List<DownloadItem>) {
    if (items.isEmpty()) return
    val actions = LocalWebActions.current
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { d ->
            val st = actions.states[d.url]
            val saved = d.saved.isNotEmpty()
            // A big file is handed to Android's DownloadManager; its real state is read again (running / done / failed).
            val ctxApp = LocalContext.current.applicationContext
            val big = if (saved && d.saved.startsWith(Downloader.RUNNING)) {
                produceState(d.saved, d.url) {
                    while (true) {
                        val r = withContext(Dispatchers.IO) { DownloadCenter.result(ctxApp, d.url) }
                        value = r
                        if (!r.startsWith("Download chal raha hai")) break
                        delay(2000)
                    }
                }.value
            } else null
            val base = extColor(d.ext)
            val badgeBg = base.copy(alpha = if (Dsh.dark) 0.24f else 0.13f)
            val badgeFg = if (Dsh.dark) lerp(base, Color.White, 0.35f) else base
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Dsh.white).border(1.dp, Dsh.divider, RoundedCornerShape(14.dp))
                    .clickable { actions.openUrl(d.url) }.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(11.dp)).background(badgeBg), contentAlignment = Alignment.Center) {
                    Text(d.ext.ifBlank { "file" }.take(4).uppercase(Locale.ROOT), color = badgeFg, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(d.name, color = Dsh.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = listOf(sizeText(if (saved && d.size > 0) d.size else d.size), d.from, if (d.ext.equals("gguf", true)) "app me nahi chalega (.litertlm chahiye)" else "").filter { it.isNotBlank() }.joinToString("  ·  ")
                    Text(if (saved) (big ?: "Saved: ${d.saved}") else sub, color = if (saved) Dsh.greenText else Dsh.hint, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (st != null && st.error.isNotEmpty()) {
                        Text(st.error, color = Dsh.deleteText, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.width(8.dp))
                when {
                    saved -> when {
                        big == null || big.startsWith("Poori ho gayi") -> Icon(Icons.Filled.Check, "Saved", tint = Dsh.green, modifier = Modifier.size(24.dp))
                        big.startsWith("Download chal raha hai") -> Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = Dsh.orange, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
                            Box(Modifier.size(34.dp).clip(CircleShape).clickable { actions.cancel(d.url) }, contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Close, "Download cancel karo", tint = Dsh.deleteText, modifier = Modifier.size(20.dp))
                            }
                        }
                        else -> Icon(Icons.Filled.Close, "Download nahi hua", tint = Dsh.deleteText, modifier = Modifier.size(24.dp))
                    }
                    st != null && st.error.isEmpty() -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).clip(CircleShape).clickable { actions.cancel(d.url) }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Close, "Download cancel karo", tint = Dsh.deleteText, modifier = Modifier.size(20.dp))
                        }
                        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                        if (st.total > 0) {
                            CircularProgressIndicator(progress = { (st.done.toFloat() / st.total).coerceIn(0f, 1f) }, color = Dsh.orange, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
                        } else {
                            CircularProgressIndicator(color = Dsh.orange, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp)) } } } else -> Box(
                        Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(if (st != null) Dsh.deleteBg else Dsh.softOrange)
                            .clickable { actions.download(msgId, d) }.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (st != null) "Retry" else "Download", color = if (st != null) Dsh.deleteText else Dsh.accentText, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
