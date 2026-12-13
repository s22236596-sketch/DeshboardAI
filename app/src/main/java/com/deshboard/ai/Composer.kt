package com.deshboard.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deshboard.ai.web.Att
import com.deshboard.ai.web.Atts
import com.deshboard.ai.web.Mode

/** The message box used on the home dashboard and in chats: attachment tray, text, then + / web / mode / mic / send. */
@Composable
internal fun Composer(
    draft: String,
    onDraft: (String) -> Unit,
    atts: List<Att>,
    importing: Int,
    onRemove: (Att) -> Unit,
    onOpenAtt: (Int) -> Unit,
    webOn: Boolean,
    onWeb: (Boolean) -> Unit,
    mode: Mode,
    onMode: (Mode) -> Unit,
    generating: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onPlus: () -> Unit,
    onMic: () -> Unit,
    focus: FocusRequester,
    placeholder: String
) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            .shadow(3.dp, shape).background(Dsh.white, shape).border(1.dp, Dsh.border, shape)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        if (atts.isNotEmpty() || importing > 0) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                items(atts, key = { it.id }) { a -> TrayTile(a, { onOpenAtt(atts.indexOf(a)) }) { onRemove(a) } }
                items(importing) {
                    Box(Modifier.size(76.dp).clip(RoundedCornerShape(14.dp)).background(Dsh.altBg), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Dsh.orange, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                }
            }
            if (atts.size > 1) Text("${atts.size} files attached", color = Dsh.hint, fontSize = 11.5.sp, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
            if (draft.isEmpty()) Text(placeholder, color = Dsh.hint, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                value = draft,
                onValueChange = onDraft,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                textStyle = TextStyle(color = Dsh.text, fontSize = 17.sp),
                cursorBrush = SolidColor(Dsh.orange),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                maxLines = 6
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Filled.Add, "Attach and tools", Dsh.altBg, Dsh.text, onPlus)
            Spacer(Modifier.width(8.dp))
            Chip(webOn, { onWeb(!webOn) }) {
                Icon(Icons.Outlined.Language, "Web search", tint = if (webOn) Dsh.accentText else Dsh.hint, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (webOn) "Web" else "Web off", color = if (webOn) Dsh.accentText else Dsh.hint, fontSize = 13.sp, maxLines = 1)
            }
            Spacer(Modifier.width(6.dp))
            var menu by remember { mutableStateOf(false) }
            Box {
                Chip(false, { menu = true }) {
                    Text(mode.label, color = Dsh.text, fontSize = 13.sp, maxLines = 1)
                    Icon(Icons.Filled.KeyboardArrowDown, "Jawab mode", tint = Dsh.hint, modifier = Modifier.size(17.dp))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Dsh.card) {
                    Mode.entries.forEach { m ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(m.label, color = Dsh.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Text(m.hint, color = Dsh.hint, fontSize = 12.sp)
                                }
                            },
                            trailingIcon = { if (m == mode) Icon(Icons.Filled.Check, "Selected", tint = Dsh.orange) },
                            onClick = { menu = false; onMode(m) }
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            RoundButton(Icons.Outlined.MicNone, "Voice input", Color.Transparent, Dsh.text, onMic)
            Spacer(Modifier.width(4.dp))
            val ready = generating || draft.isNotBlank() || atts.isNotEmpty()
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(if (ready) Dsh.button else Dsh.button.copy(alpha = 0.4f))
                    .focusProperties { canFocus = false }
                    .clickable { if (generating) onStop() else if (ready) onSend() },
                contentAlignment = Alignment.Center
            ) {
                Icon(if (generating) Icons.Filled.Stop else Icons.Filled.ArrowUpward, if (generating) "Stop" else "Send message", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, bg: Color, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(bg).focusProperties { canFocus = false }.clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, label, tint = tint, modifier = Modifier.size(22.dp)) }
}

@Composable
private fun Chip(on: Boolean, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.height(34.dp).clip(CircleShape).background(if (on) Dsh.softOrange else Color.Transparent)
            .border(1.dp, if (on) Dsh.softOrange else Dsh.border, CircleShape)
            .focusProperties { canFocus = false }.clickable(onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlusSheet(
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onVideo: () -> Unit,
    onPhotos: () -> Unit,
    onFiles: () -> Unit,
    webOn: Boolean,
    onWeb: (Boolean) -> Unit,
    mode: Mode,
    onMode: (Mode) -> Unit,
    onBrowser: () -> Unit,
    onPlayStore: () -> Unit,
    onDownloads: () -> Unit,
    running: Int,
    onPrompts: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Dsh.bg) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile(Icons.Outlined.PhotoCamera, "Camera", Modifier.weight(1f), onCamera)
                Tile(Icons.Outlined.Videocam, "Video", Modifier.weight(1f), onVideo)
                Tile(Icons.Outlined.PhotoLibrary, "Photos", Modifier.weight(1f), onPhotos)
                Tile(Icons.Outlined.AttachFile, "Files / ZIP", Modifier.weight(1f), onFiles)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Language, null, tint = Dsh.secondary, modifier = Modifier.size(22.dp))
                Text("Web search", color = Dsh.text, fontSize = 16.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
                Switch(checked = webOn, onCheckedChange = onWeb, colors = SwitchDefaults.colors(checkedTrackColor = Dsh.orange, checkedThumbColor = Color.White))
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Mode.entries.forEach { m ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (m == mode) Dsh.softOrange else Dsh.altBg)
                            .clickable { onMode(m) }.padding(vertical = 10.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(m.label, color = if (m == mode) Dsh.accentText else Dsh.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(if (m == Mode.LOW) "tez" else if (m == Mode.MAX) "soch kar" else "normal", color = Dsh.hint, fontSize = 11.5.sp)
                    }
                }
            }
            SheetRow(Icons.Outlined.Public, "Browser (websites kholo)", "", onBrowser)
            SheetRow(Icons.Outlined.ShoppingBag, "Play Store search", "", onPlayStore)
            SheetRow(Icons.Outlined.Download, "Downloads", if (running > 0) "$running chal rahe" else "", onDownloads)
            SheetRow(Icons.Outlined.BookmarkBorder, "Saved prompts", "", onPrompts)
        }
    }
}

@Composable
private fun Tile(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(82.dp).clip(RoundedCornerShape(16.dp)).background(Dsh.card).border(1.dp, Dsh.divider, RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = Dsh.text, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, color = Dsh.text, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun SheetRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(50.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Dsh.secondary, modifier = Modifier.size(22.dp))
        Text(title, color = Dsh.text, fontSize = 16.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
        if (value.isNotEmpty()) Text(value, color = Dsh.accentText, fontSize = 13.sp)
    }
}

/** Every running download with its progress and a Cancel button. Shown above the message box. */
@Composable
internal fun DownloadBar(items: List<Dl>, onCancel: (Dl) -> Unit) {
    if (items.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.take(2).forEach { DownloadRow(it, onCancel) }
        if (items.size > 2) Text("+${items.size - 2} aur download (+ menu > Downloads)", color = Dsh.hint, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun DownloadRow(d: Dl, onCancel: (Dl) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Dsh.softOrange).padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(d.name, color = Dsh.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val info = if (d.total > 0) "${(d.done * 100 / d.total).coerceIn(0, 100)}%  ·  ${Atts.size(d.done)} / ${Atts.size(d.total)}" else Atts.size(d.done)
            Text(info, color = Dsh.hint, fontSize = 11.5.sp)
            if (d.total > 0) LinearProgressIndicator(progress = { (d.done.toFloat() / d.total).coerceIn(0f, 1f) }, color = Dsh.orange, trackColor = Dsh.divider, modifier = Modifier.fillMaxWidth().padding(top = 3.dp))
            else LinearProgressIndicator(color = Dsh.orange, trackColor = Dsh.divider, modifier = Modifier.fillMaxWidth().padding(top = 3.dp))
        }
        Spacer(Modifier.width(6.dp))
        Box(Modifier.size(38.dp).clip(CircleShape).clickable { onCancel(d) }, contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Close, "Download cancel karo", tint = Dsh.deleteText, modifier = Modifier.size(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadsSheet(items: List<Dl>, onCancel: (Dl) -> Unit, onFolder: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Dsh.bg) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Downloads", color = Dsh.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (items.isEmpty()) Text("Abhi koi download nahi chal raha.", color = Dsh.hint, fontSize = 14.sp)
            items.forEach { DownloadRow(it, onCancel) }
            TextButton(onClick = onFolder) { Text("Phone ka Downloads folder kholo", color = Dsh.orange) }
        }
    }
}
