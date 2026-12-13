package com.deshboard.ai

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.deshboard.ai.web.AdBlock
import com.deshboard.ai.web.Commands
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicBoolean

/** What is typed in the address bar: a web address, or else a Google search. */
private fun target(typed: String): String {
    val t = typed.trim()
    return when {
        t.startsWith("https://") -> t
        t.startsWith("http://") -> "https://" + t.removePrefix("http://")
        ' ' !in t && '.' in t -> "https://$t"
        else -> "https://www.google.com/search?q=" + URLEncoder.encode(t, "UTF-8")
    }
}

/** In-app browser with a basic ad blocker. Files a page offers go through the app's downloader (so they can be cancelled). */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun BrowserScreen(
    start: String,
    downloads: List<Dl>,
    onCancelDownload: (Dl) -> Unit,
    onDownload: (url: String, name: String) -> Unit,
    onExternal: (String) -> Unit,
    onAsk: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var address by remember { mutableStateOf(start) }
    var progress by remember { mutableFloatStateOf(0f) }
    var canBack by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }
    var offer by remember { mutableStateOf<Pair<String, String>?>(null) } // url to file name
    val block = remember { AtomicBoolean(true) }
    var blockOn by remember { mutableStateOf(true) }

    val web = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                    if (!request.isForMainFrame && block.get() && AdBlock.isAd(request.url.host)) {
                        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    } else null

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val u = request.url
                    if (u.scheme == "https") return block.get() && AdBlock.isAd(u.host)
                    if (u.scheme == "http") {
                        view.loadUrl("https://" + u.toString().substringAfter("://"))
                        return true
                    }
                    // Only a tap may hand over to another app, and only for these kinds of link.
                    if (request.hasGesture() && u.scheme in setOf("market", "tel", "mailto")) {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (_: Exception) { }
                    }
                    return true
                }

                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) { address = url }

                override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                    address = url
                    canBack = view.canGoBack()
                    canForward = view.canGoForward()
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress / 100f }
            }
            setDownloadListener { url, _, disposition, mime, _ ->
                if (url.startsWith("http")) offer = url to URLUtil.guessFileName(url, disposition, mime)
                else Toast.makeText(context, "Is tarah ki file yahan se download nahi hoti. Bahar ke browser me kholo.", Toast.LENGTH_LONG).show()
            }
            loadUrl(start)
        }
    }
    DisposableEffect(Unit) { onDispose { web.stopLoading(); web.destroy() } }
    BackHandler { if (web.canGoBack()) web.goBack() else onClose() }

    fun load(url: String) {
        focus.clearFocus()
        address = url
        web.loadUrl(url)
    }

    Column(
        Modifier.fillMaxSize().background(Dsh.bg).pointerInput(Unit) {}.statusBarsPadding().navigationBarsPadding().imePadding()
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            BarIcon(Icons.Filled.Close, "Browser band karo", true, onClose)
            var typed by remember(address) { mutableStateOf(address) }
            Box(Modifier.weight(1f).clip(CircleShape).background(Dsh.altBg).padding(horizontal = 14.dp, vertical = 10.dp)) {
                BasicTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Dsh.text, fontSize = 14.sp),
                    cursorBrush = SolidColor(Dsh.orange),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { if (typed.isNotBlank()) load(target(typed)) }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            BarIcon(Icons.Filled.Refresh, "Reload", true) { web.reload() }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Pill(if (blockOn) "Ad block: On" else "Ad block: Off", blockOn) { blockOn = !blockOn; block.set(blockOn); web.reload() }
            Commands.SITES.filter { it.key in setOf("google", "play", "youtube", "github", "hf", "fdroid", "amazon", "flipkart", "wikipedia") }
                .forEach { s -> Pill(s.label, false) { load(s.home) } }
        }
        if (progress in 0.01f..0.99f) LinearProgressIndicator(progress = { progress }, color = Dsh.orange, trackColor = Dsh.divider, modifier = Modifier.fillMaxWidth())
        AndroidView(factory = { web }, modifier = Modifier.weight(1f).fillMaxWidth())
        DownloadBar(downloads, onCancelDownload)
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BarIcon(Icons.Filled.ArrowBack, "Peeche", canBack) { web.goBack() }
            BarIcon(Icons.Filled.ArrowForward, "Aage", canForward) { web.goForward() }
            Spacer(Modifier.weight(1f))
            Pill("AI se is page ke baare me poochho", true) { onAsk(web.url ?: address) }
            Spacer(Modifier.weight(1f))
            BarIcon(Icons.Outlined.OpenInBrowser, "Bahar ke browser me kholo", true) { onExternal(web.url ?: address) }
        }
    }

    offer?.let { (url, name) ->
        AlertDialog(
            onDismissRequest = { offer = null },
            containerColor = Dsh.card,
            title = { Text("Download karein?", color = Dsh.text) },
            text = { Text(name, color = Dsh.secondary, maxLines = 3, overflow = TextOverflow.Ellipsis) },
            confirmButton = { TextButton(onClick = { offer = null; onDownload(url, name) }) { Text("Download", color = Dsh.orange) } },
            dismissButton = { TextButton(onClick = { offer = null }) { Text("Cancel", color = Dsh.secondary) } }
        )
    }
}

@Composable
private fun BarIcon(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = if (enabled) Dsh.text else Dsh.border, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun Pill(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(if (on) Dsh.softOrange else Dsh.bg).border(1.dp, Dsh.border, CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp)
    ) { Text(label, color = if (on) Dsh.accentText else Dsh.text, fontSize = 12.5.sp, maxLines = 1) }
}
