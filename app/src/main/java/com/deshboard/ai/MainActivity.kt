package com.deshboard.ai

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private object Dsh {
    val bg = Color(0xFFFDFBF8)
    val orange = Color(0xFFF07C4A)
    val button = Color(0xFFF2702A)
    val buttonEnd = Color(0xFFF86E22)
    val userBubble = Color(0xFFFDEDDC)
    val white = Color(0xFFFFFFFF)
    val card = Color(0xFFFEFBF8)
    val text = Color(0xFF000004)
    val secondary = Color(0xFF514D4E)
    val hint = Color(0xFF79787F)
    val border = Color(0xFFD2CECD)
    val divider = Color(0xFFECECEB)
    val green = Color(0xFF46CE9D)
    val greenBg = Color(0xFFE7F5E8)
    val greenText = Color(0xFF005310)
    val softOrange = Color(0xFFFEF0E7)
    val sidebarSelected = Color(0xFFFEEFE8)
    val warning = Color(0xFFFEF1E8)
    val warningText = Color(0xFF7D1A00)
    val deleteBg = Color(0xFFFEE6E4)
    val deleteText = Color(0xFFEB0403)
}

private enum class Page { Home, Chat, Modules, Settings, ModuleDetail }
private enum class ModuleFilter { All, Loaded, NotLoaded }

private data class AiModule(
    val id: String,
    val name: String,
    val size: String,
    val image: Int,
    val loaded: Boolean,
    val type: String = "GGUF",
    val location: String = "Device storage",
    val lastUsed: String = "Abhi"
)

private data class ChatMessage(val text: String, val fromUser: Boolean, val time: String = "9:41 AM")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.decorView.systemUiVisibility =
            (window.decorView.systemUiVisibility or android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR)
        setContent {
            MaterialTheme {
                DeshboardApp()
            }
        }
    }
}

@Composable
private fun DeshboardApp() {
    val context = LocalContext.current
    var page by remember { mutableStateOf(Page.Home) }
    var drawerOpen by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(ModuleFilter.All) }
    var selectedModuleId by remember { mutableStateOf("gemma") }
    var dialog by remember { mutableStateOf<String?>(null) }
    var hinglish by remember { mutableStateOf(true) }
    var streaming by remember { mutableStateOf(true) }
    var themeName by remember { mutableStateOf("System") }
    var fontSizeName by remember { mutableStateOf("Medium") }
    var defaultModule by remember { mutableStateOf("Gemma 2B") }
    var draft by remember { mutableStateOf("") }
    val modules: SnapshotStateList<AiModule> = remember {
        mutableStateListOf(
            AiModule("gemma", "Gemma 2B", "1.4 GB", R.drawable.mod_gemma, true),
            AiModule("phi", "Phi 3 Mini", "2.2 GB", R.drawable.mod_phi, false),
            AiModule("llama", "Llama 3.2 1B", "1.1 GB", R.drawable.mod_llama, false)
        )
    }
    val messages = remember {
        mutableStateListOf(
            ChatMessage("Mere APK ka dashboard kaisa hona chahiye?", true),
            ChatMessage("Simple, clean aur fast rakho. Pehle Naya Chat, Modules aur Settings ko clear cards mein dikhao.", false)
        )
    }
    val currentModule = modules.firstOrNull { it.id == selectedModuleId } ?: modules.firstOrNull()

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    fun updateModule(id: String, change: (AiModule) -> AiModule) {
        val index = modules.indexOfFirst { it.id == id }
        if (index >= 0) modules[index] = change(modules[index])
    }
    fun openChat() {
        page = Page.Chat
        drawerOpen = false
    }
    fun sendMessage() {
        val clean = draft.trim()
        if (clean.isNotEmpty()) {
            messages.add(ChatMessage(clean, true))
            messages.add(ChatMessage("UI prototype ready hai. Real on-device AI runtime abhi connect nahi hua hai.", false))
            draft = ""
        }
    }

    BackHandler(enabled = drawerOpen || page == Page.ModuleDetail || page == Page.Chat) {
        when {
            drawerOpen -> drawerOpen = false
            page == Page.ModuleDetail -> page = Page.Modules
            page == Page.Chat -> page = Page.Home
        }
    }

    Box(Modifier.fillMaxSize().background(Dsh.bg).statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            when (page) {
                Page.Home -> HomeScreen(
                    onMenu = { drawerOpen = true },
                    onSearch = { toast("Search UI prototype") },
                    onNewChat = ::openChat,
                    onModules = { page = Page.Modules },
                    onRecent = ::openChat,
                    onTab = { page = it }
                )
                Page.Chat -> ChatScreen(
                    module = currentModule?.name ?: defaultModule,
                    draft = draft,
                    onDraft = { draft = it },
                    messages = messages,
                    onMenu = { drawerOpen = true },
                    onSend = ::sendMessage,
                    onBack = { page = Page.Home },
                    onToast = ::toast
                )
                Page.Modules -> ModulesScreen(
                    modules = modules,
                    filter = filter,
                    onFilter = { filter = it },
                    onImport = { toast("Module import UI ready; model runtime integration pending") },
                    onSelect = { selectedModuleId = it; page = Page.ModuleDetail },
                    onLoad = { module -> updateModule(module.id) { it.copy(loaded = !it.loaded) } },
                    onDelete = { dialog = it },
                    onTab = { page = it }
                )
                Page.ModuleDetail -> currentModule?.let { module ->
                    ModuleDetailScreen(
                        module = module,
                        onBack = { page = Page.Modules },
                        onUnload = { updateModule(module.id) { it.copy(loaded = !it.loaded) } },
                        onDelete = { dialog = module.id },
                        onCancel = { page = Page.Modules },
                        onToast = ::toast
                    )
                }
                Page.Settings -> SettingsScreen(
                    defaultModule = defaultModule,
                    onDefaultModule = {
                        val names = modules.map { it.name }
                        defaultModule = names[(names.indexOf(defaultModule) + 1).mod(names.size)]
                    },
                    hinglish = hinglish,
                    onHinglish = { hinglish = it },
                    streaming = streaming,
                    onStreaming = { streaming = it },
                    fontSizeName = fontSizeName,
                    onFontSize = { fontSizeName = when (fontSizeName) { "Small" -> "Medium"; "Medium" -> "Large"; else -> "Small" } },
                    themeName = themeName,
                    onTheme = { themeName = when (themeName) { "System" -> "Light"; "Light" -> "Dark"; else -> "System" } },
                    onImported = { page = Page.Modules },
                    onClearHistory = { dialog = "clear-history" },
                    onTab = { page = it },
                    onAbout = { dialog = "about" }
                )
            }
        }

        AnimatedVisibility(
            visible = drawerOpen,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(130))
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable { drawerOpen = false })
                AnimatedVisibility(
                    visible = drawerOpen,
                    modifier = Modifier.align(Alignment.CenterStart),
                    enter = slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(240)),
                    exit = slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(190))
                ) {
                    DrawerSheet(
                        onSelect = { target ->
                            drawerOpen = false
                            when (target) {
                                "chat" -> page = Page.Chat
                                "modules" -> page = Page.Modules
                                "settings" -> page = Page.Settings
                                "home" -> page = Page.Home
                                else -> toast("${target} — UI prototype")
                            }
                        }
                    )
                }
            }
        }
    }

    val deleteId = dialog?.takeIf { it != "clear-history" && it != "about" }
    if (deleteId != null) {
        val target = modules.firstOrNull { it.id == deleteId }
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Delete module?") },
            text = { Text("${target?.name ?: "This module"} ko device se remove karna hai? Yeh demo action hai.") },
            confirmButton = {
                TextButton(onClick = {
                    val index = modules.indexOfFirst { it.id == deleteId }
                    if (index >= 0 && modules.size > 1) modules.removeAt(index)
                    selectedModuleId = modules.firstOrNull()?.id ?: ""
                    dialog = null
                    page = Page.Modules
                }) { Text("Delete", color = Dsh.deleteText) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } }
        )
    } else if (dialog == "clear-history") {
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Clear chat history?") },
            text = { Text("Demo conversation clear ho jayegi. Is prototype mein data device par save nahi hota.") },
            confirmButton = {
                TextButton(onClick = { messages.clear(); dialog = null; toast("Chat history cleared") }) { Text("Clear", color = Dsh.deleteText) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } }
        )
    } else if (dialog == "about") {
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Deshboard AI") },
            text = { Text("Private, on-device AI dashboard ka UI prototype. Version 0.1.0") },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun HomeScreen(
    onMenu: () -> Unit,
    onSearch: () -> Unit,
    onNewChat: () -> Unit,
    onModules: () -> Unit,
    onRecent: () -> Unit,
    onTab: (Page) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButtonDsh(Icons.Filled.Menu, "Open menu", onMenu, 42)
            Spacer(Modifier.width(10.dp))
            Image(painterResource(R.drawable.logo_leaf), null, Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Deshboard AI", color = Dsh.text, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Dsh.green))
                    Spacer(Modifier.width(6.dp))
                    Text("Offline · Local AI", color = Dsh.hint, fontSize = 13.sp)
                }
            }
            IconButtonDsh(Icons.Filled.Search, "Search", onSearch, 42)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(18.dp)).background(Dsh.softOrange)
            ) {
                Image(
                    painterResource(R.drawable.hero_desk),
                    contentDescription = "Warm desk with a laptop and notebook",
                    modifier = Modifier.fillMaxHeight().fillMaxWidth(0.62f).align(Alignment.CenterEnd),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.horizontalGradient(listOf(Dsh.bg, Dsh.bg.copy(alpha = 0.96f), Dsh.bg.copy(alpha = 0.56f), Color.Transparent), endX = 660f)
                    )
                )
                Column(
                    Modifier.align(Alignment.CenterStart).fillMaxWidth(0.65f).padding(start = 10.dp, top = 10.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Aaj kya\nbanana hai?", color = Dsh.text, fontSize = 34.sp, lineHeight = 37.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Apne device par private AI se baat karo", color = Dsh.secondary, fontSize = 14.sp, lineHeight = 18.sp)
                    Row(
                        Modifier.clip(CircleShape).background(Color(0xFFEAF4E7)).clickable(onClick = onModules).padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Memory, null, tint = Color(0xFF315F3E), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("2 modules ready", color = Color(0xFF315F3E), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(5.dp))
                        Icon(Icons.Filled.ChevronRight, null, tint = Color(0xFF315F3E), modifier = Modifier.size(18.dp))
                    }
                }
            }
            SurfaceCard(
                Modifier.fillMaxWidth().height(104.dp).clickable(onClick = onNewChat),
                radius = 18.dp
            ) {
                Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(68.dp).clip(CircleShape).background(Dsh.orange), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Add, null, tint = Color.White, modifier = Modifier.size(40.dp))
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Naya Chat", color = Dsh.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("Kuch bhi poochho, likho ya plan banao", color = Dsh.hint, fontSize = 14.sp, maxLines = 2)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = Dsh.secondary, modifier = Modifier.size(26.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FeatureCard(Modifier.weight(1f), Icons.Filled.Widgets, "Gemma 2B", "Local model ke saath kaam karo", onModules)
                FeatureCard(Modifier.weight(1f), Icons.Filled.Bolt, "Quick Prompt", "Tayyar prompts se jaldi shuru karo", onNewChat)
                FeatureCard(Modifier.weight(1f), Icons.Filled.Description, "Recent Chats", "Apni pichli baatein dobara kholo", onRecent)
            }
            SurfaceCard(Modifier.fillMaxWidth().height(74.dp), radius = 16.dp) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFFEAF4E7)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Shield, null, tint = Color(0xFF315F3E), modifier = Modifier.size(27.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("100% Private", color = Dsh.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("Sab kuch aapke device par. Koi data bahar nahi jaata.", color = Dsh.hint, fontSize = 12.sp, maxLines = 2)
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
        BottomNav(Page.Home, onTab)
    }
}

@Composable
private fun FeatureCard(modifier: Modifier, icon: ImageVector, title: String, detail: String, onClick: () -> Unit) {
    SurfaceCard(modifier.height(172.dp).clickable(onClick = onClick), radius = 16.dp) {
        Column(Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 16.dp)) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(Dsh.softOrange), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Dsh.orange, modifier = Modifier.size(27.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(title, color = Dsh.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(detail, color = Dsh.hint, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Filled.ChevronRight, null, tint = Dsh.secondary, modifier = Modifier.size(21.dp).align(Alignment.End))
        }
    }
}

@Composable
private fun ChatScreen(
    module: String,
    draft: String,
    onDraft: (String) -> Unit,
    messages: List<ChatMessage>,
    onMenu: () -> Unit,
    onSend: () -> Unit,
    onBack: () -> Unit,
    onToast: (String) -> Unit
) {
    val scroll = rememberScrollState()
    val clipboard = LocalClipboardManager.current
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButtonDsh(Icons.Filled.Menu, "Open menu", onMenu, 40)
            Spacer(Modifier.width(10.dp))
            Text("Deshboard ", color = Dsh.text, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
            Text("AI", color = Dsh.orange, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            IconButtonDsh(Icons.Filled.Search, "Search", { onToast("Search UI prototype") }, 40)
            IconButtonDsh(Icons.Filled.MoreVert, "More options", { onToast("Chat options") }, 36)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo_sparkle), null, Modifier.size(48.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(module, color = Dsh.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(Dsh.green))
                    Spacer(Modifier.width(7.dp))
                    Text("Loaded", color = Dsh.hint, fontSize = 15.sp)
                }
            }
            Box(Modifier.clip(CircleShape).background(Dsh.softOrange).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text("$module · Local", color = Color(0xFFB54F25), fontSize = 12.sp)
            }
        }
        Divider(color = Dsh.divider, thickness = 1.dp, modifier = Modifier.padding(top = 8.dp))
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            messages.forEachIndexed { index, message ->
                if (message.fromUser) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextBubble(message.text, true, Modifier.weight(1f, fill = false).widthIn(max = 300.dp))
                            Box(Modifier.size(40.dp).clip(CircleShape).background(Dsh.softOrange), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Person, null, tint = Dsh.orange, modifier = Modifier.size(25.dp))
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text("${message.time}  ✓✓", color = Dsh.hint, fontSize = 11.sp, modifier = Modifier.padding(end = 48.dp))
                    }
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Image(painterResource(R.drawable.logo_sparkle), null, Modifier.size(38.dp))
                            TextBubble(message.text, false, Modifier.weight(1f, fill = false).widthIn(max = 320.dp))
                        }
                        Text(message.time, color = Dsh.hint, fontSize = 11.sp, modifier = Modifier.padding(start = 49.dp, top = 5.dp))
                        Row(Modifier.padding(start = 48.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SmallAction(Icons.Outlined.ContentCopy, "Copy") {
                                clipboard.setText(AnnotatedString(message.text))
                                onToast("Copied")
                            }
                            SmallAction(Icons.Filled.Refresh, "Regenerate") { onToast("Regenerate — demo only") }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).imePadding()
                .shadow(2.dp, RoundedCornerShape(24.dp)).background(Dsh.white, RoundedCornerShape(24.dp))
                .border(1.dp, Dsh.border, RoundedCornerShape(24.dp)).padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButtonDsh(Icons.Outlined.AttachFile, "Attach file", { onToast("Attachment picker integration pending") }, 38, Dsh.text)
            Divider(color = Dsh.divider, modifier = Modifier.width(1.dp).height(34.dp))
            Box(Modifier.weight(1f).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (draft.isEmpty()) Text("Yahan message likho...", color = Dsh.hint, fontSize = 17.sp)
                BasicTextField(
                    value = draft,
                    onValueChange = onDraft,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Dsh.text, fontSize = 17.sp),
                    singleLine = true
                )
            }
            IconButtonDsh(Icons.Outlined.MicNone, "Voice input", { onToast("Voice input permission/integration pending") }, 38, Dsh.text)
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier.size(50.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Dsh.button, Dsh.buttonEnd)))
                    .clickable(onClick = onSend),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Send, "Send message", tint = Color.White, modifier = Modifier.size(23.dp)) }
        }
    }
}

@Composable
private fun TextBubble(text: String, user: Boolean, modifier: Modifier = Modifier) {
    val animated by animateColorAsState(if (user) Dsh.userBubble else Dsh.white, animationSpec = tween(180), label = "bubble")
    Box(
        modifier.clip(RoundedCornerShape(if (user) 20.dp else 20.dp))
            .background(animated)
            .then(if (user) Modifier else Modifier.border(1.dp, Dsh.divider, RoundedCornerShape(20.dp)))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(text, color = Dsh.text, fontSize = 17.sp, lineHeight = 24.sp)
    }
}

@Composable
private fun SmallAction(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, Dsh.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Dsh.text, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(7.dp))
        Text(title, color = Dsh.text, fontSize = 13.sp)
    }
}

@Composable
private fun ModulesScreen(
    modules: List<AiModule>,
    filter: ModuleFilter,
    onFilter: (ModuleFilter) -> Unit,
    onImport: () -> Unit,
    onSelect: (String) -> Unit,
    onLoad: (AiModule) -> Unit,
    onDelete: (String) -> Unit,
    onTab: (Page) -> Unit
) {
    val filtered = when (filter) {
        ModuleFilter.All -> modules
        ModuleFilter.Loaded -> modules.filter { it.loaded }
        ModuleFilter.NotLoaded -> modules.filterNot { it.loaded }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo_robot), null, Modifier.size(44.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Deshboard AI", color = Dsh.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Apna AI. Apne device pe.", color = Dsh.hint, fontSize = 13.sp)
            }
            IconButtonDsh(Icons.Filled.MoreVert, "More options", { }, 38)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Modules", color = Dsh.text, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
            Text("Apne local AI models manage karo", color = Dsh.secondary, fontSize = 16.sp)
            Row(
                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(13.dp)).background(Dsh.softOrange)
                    .border(1.5.dp, Color(0xFFF84E00), RoundedCornerShape(13.dp)).clickable(onClick = onImport),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Add, null, tint = Dsh.button, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text("Import Module", color = Dsh.button, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                FilterChipDsh("All", filter == ModuleFilter.All) { onFilter(ModuleFilter.All) }
                FilterChipDsh("Loaded", filter == ModuleFilter.Loaded) { onFilter(ModuleFilter.Loaded) }
                FilterChipDsh("Not Loaded", filter == ModuleFilter.NotLoaded) { onFilter(ModuleFilter.NotLoaded) }
            }
            filtered.forEach { module ->
                ModuleCard(module, onSelect = { onSelect(module.id) }, onLoad = { onLoad(module) }, onDelete = { onDelete(module.id) })
            }
            if (filtered.isEmpty()) Text("Is filter mein koi module nahi hai.", color = Dsh.hint, modifier = Modifier.padding(20.dp))
            Spacer(Modifier.height(5.dp))
        }
        BottomNav(Page.Modules, onTab)
    }
}

@Composable
private fun FilterChipDsh(label: String, selected: Boolean, onClick: () -> Unit) {
    val color by animateColorAsState(if (selected) Dsh.button else Dsh.bg, label = "filter-chip")
    val foreground by animateColorAsState(if (selected) Color.White else Dsh.text, label = "filter-text")
    Box(
        Modifier.clip(CircleShape).background(color).border(1.dp, if (selected) color else Dsh.border, CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = foreground, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium) }
}

@Composable
private fun ModuleCard(module: AiModule, onSelect: () -> Unit, onLoad: () -> Unit, onDelete: () -> Unit) {
    SurfaceCard(Modifier.fillMaxWidth(), radius = 16.dp) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(module.image), module.name, Modifier.size(56.dp).clip(RoundedCornerShape(15.dp)).clickable(onClick = onSelect))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f).clickable(onClick = onSelect)) {
                    Text(module.name, color = Dsh.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text(if (module.loaded) "Ready  ·  ${module.size}" else "Not loaded  ·  ${module.size}", color = Dsh.hint, fontSize = 14.sp)
                    if (module.loaded) {
                        Spacer(Modifier.height(5.dp))
                        Box(Modifier.clip(CircleShape).background(Dsh.greenBg).padding(horizontal = 9.dp, vertical = 4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF40A55C)))
                                Spacer(Modifier.width(5.dp))
                                Text("Loaded", color = Dsh.greenText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                IconButtonDsh(Icons.Filled.MoreVert, "More actions", onSelect, 34, Dsh.secondary)
            }
            if (module.loaded) {
                Divider(color = Dsh.divider, modifier = Modifier.padding(vertical = 10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionButton("Unload", Modifier.weight(1f), false, Icons.Filled.PowerSettingsNew, onLoad)
                    ActionButton("Delete", Modifier.weight(1f), true, Icons.Filled.Delete, onDelete)
                }
            } else {
                Spacer(Modifier.height(12.dp))
                ActionButton("Load", Modifier.fillMaxWidth(), false, Icons.Filled.Download, onLoad, filled = true)
            }
        }
    }
}

@Composable
private fun ModuleDetailScreen(
    module: AiModule,
    onBack: () -> Unit,
    onUnload: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    onToast: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().height(62.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButtonDsh(Icons.Filled.ArrowBack, "Back", onBack, 42)
            Text(module.name, color = Dsh.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 12.dp))
            IconButtonDsh(Icons.Filled.MoreVert, "More options", { onToast("Module options") }, 38)
        }
        SurfaceCard(Modifier.fillMaxWidth(), radius = 20.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 22.dp)) {
                Image(painterResource(R.drawable.mod_gemma_big.takeIf { module.id == "gemma" } ?: module.image), module.name, Modifier.size(110.dp).align(Alignment.CenterHorizontally).clip(RoundedCornerShape(24.dp)))
                Spacer(Modifier.height(12.dp))
                Text(module.name, color = Dsh.text, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(12.dp))
                Box(Modifier.clip(CircleShape).background(Dsh.softOrange).align(Alignment.CenterHorizontally).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(if (module.loaded) "Loaded" else "Not loaded", color = Color(0xFFB54F25), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Divider(color = Dsh.divider, modifier = Modifier.padding(vertical = 14.dp))
                DetailRow(Icons.Filled.Storage, "Size", module.size)
                DetailRow(Icons.Filled.Description, "Type", module.type)
                DetailRow(Icons.Outlined.FolderOpen, "Location", module.location)
                DetailRow(Icons.Outlined.AccessTime, "Last used", if (module.loaded) module.lastUsed else "—")
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Module actions", color = Dsh.text, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp))
        ActionButton(if (module.loaded) "Unload module" else "Load module", Modifier.fillMaxWidth(), false, Icons.Filled.PowerSettingsNew, onUnload, filled = true)
        Spacer(Modifier.height(9.dp))
        ActionButton("Delete module", Modifier.fillMaxWidth(), true, Icons.Filled.Delete, onDelete, filled = true)
        Spacer(Modifier.height(9.dp))
        Box(
            Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(14.dp)).border(1.5.dp, Dsh.orange, RoundedCornerShape(14.dp)).clickable(onClick = onCancel),
            contentAlignment = Alignment.Center
        ) { Text("Cancel", color = Dsh.button, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Dsh.warning).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.HelpOutline, null, tint = Dsh.button, modifier = Modifier.size(27.dp))
            Spacer(Modifier.width(12.dp))
            Text("Delete karne ke baad module dobara import karna padega.", color = Dsh.warningText, fontSize = 14.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String) {
    Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Dsh.hint, modifier = Modifier.size(22.dp))
        Text(label, color = Dsh.hint, fontSize = 15.sp, modifier = Modifier.padding(start = 18.dp).weight(1f))
        Text(value, color = Dsh.text, fontSize = 15.sp)
    }
    Divider(color = Dsh.divider)
}

@Composable
private fun SettingsScreen(
    defaultModule: String,
    onDefaultModule: () -> Unit,
    hinglish: Boolean,
    onHinglish: (Boolean) -> Unit,
    streaming: Boolean,
    onStreaming: (Boolean) -> Unit,
    fontSizeName: String,
    onFontSize: () -> Unit,
    themeName: String,
    onTheme: () -> Unit,
    onImported: () -> Unit,
    onClearHistory: () -> Unit,
    onTab: (Page) -> Unit,
    onAbout: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Settings", color = Dsh.text, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 12.dp))
            SurfaceCard(Modifier.fillMaxWidth().height(82.dp), radius = 16.dp) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(54.dp).clip(CircleShape).background(Dsh.softOrange), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Person, null, tint = Dsh.orange, modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Shahnawaz", color = Dsh.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Local AI mode", color = Dsh.hint, fontSize = 15.sp)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = Dsh.hint, modifier = Modifier.size(23.dp))
                }
            }
            Text("Chat", color = Dsh.hint, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 3.dp, bottom = (-8).dp))
            SettingsGroup {
                SettingRow(Icons.Filled.Widgets, "Default module", defaultModule, onDefaultModule)
                SettingToggle(Icons.Outlined.ChatBubbleOutline, "Hinglish replies", hinglish, onHinglish)
                SettingToggle(Icons.Filled.Bolt, "Streaming animation", streaming, onStreaming)
                SettingRow(Icons.Outlined.TextFields, "Message font size", fontSizeName, onFontSize)
            }
            Text("Storage", color = Dsh.hint, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 3.dp, bottom = (-8).dp))
            SettingsGroup {
                SettingRow(Icons.Filled.Download, "Imported modules", "", onImported)
                SettingRow(Icons.Filled.Delete, "Clear chat history", "", onClearHistory)
            }
            Text("App", color = Dsh.hint, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 3.dp, bottom = (-8).dp))
            SettingsGroup {
                SettingRow(Icons.Outlined.Palette, "Theme", themeName, onTheme)
                SettingRow(Icons.Outlined.Info, "About Deshboard AI", "", onAbout)
            }
            Spacer(Modifier.height(5.dp))
        }
        BottomNav(Page.Settings, onTab)
    }
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Dsh.card)
            .border(1.dp, Dsh.divider, RoundedCornerShape(15.dp)).padding(horizontal = 11.dp),
        content = content
    )
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(54.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Dsh.secondary, modifier = Modifier.size(23.dp))
        Text(title, color = Dsh.text, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp).weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (value.isNotEmpty()) {
            Text(value, color = Dsh.hint, fontSize = 14.sp, maxLines = 1)
            Spacer(Modifier.width(6.dp))
        }
        Icon(Icons.Filled.ChevronRight, null, tint = Dsh.hint, modifier = Modifier.size(21.dp))
    }
    Divider(color = Dsh.divider)
}

@Composable
private fun SettingToggle(icon: ImageVector, title: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().height(54.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Dsh.secondary, modifier = Modifier.size(23.dp))
        Text(title, color = Dsh.text, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Dsh.orange,
                checkedBorderColor = Dsh.orange,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Dsh.border
            )
        )
    }
    Divider(color = Dsh.divider)
}

@Composable
private fun DrawerSheet(onSelect: (String) -> Unit) {
    Column(
        Modifier.fillMaxHeight().fillMaxWidth(0.62f).widthIn(max = 320.dp)
            .background(Dsh.bg).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo_sparkle), null, Modifier.size(38.dp))
            Spacer(Modifier.width(10.dp))
            Text("Deshboard ", color = Dsh.text, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            Text("AI", color = Dsh.orange, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(18.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).border(1.dp, Dsh.divider, RoundedCornerShape(15.dp)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(Dsh.userBubble), contentAlignment = Alignment.Center) {
                Text("S", color = Dsh.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Shahnawaz", color = Dsh.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Dsh.green))
                    Spacer(Modifier.width(6.dp))
                    Text("Local mode", color = Dsh.hint, fontSize = 12.sp)
                }
            }
            Icon(Icons.Filled.ChevronRight, null, tint = Dsh.hint)
        }
        Spacer(Modifier.height(15.dp))
        DrawerItem(Icons.Outlined.ChatBubbleOutline, "Naya Chat", selected = true) { onSelect("chat") }
        DrawerItem(Icons.Filled.History, "Recent Chats") { onSelect("recent chats") }
        DrawerItem(Icons.Outlined.BookmarkBorder, "Saved Prompts") { onSelect("saved prompts") }
        DrawerItem(Icons.Filled.Widgets, "Modules") { onSelect("modules") }
        DrawerItem(Icons.Filled.Settings, "Settings") { onSelect("settings") }
        Divider(color = Dsh.divider, modifier = Modifier.padding(vertical = 13.dp))
        Text("Recent", color = Dsh.hint, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        RecentDrawerItem("Android app ideas") { onSelect("chat") }
        RecentDrawerItem("Gemma ko load kaise kare?") { onSelect("chat") }
        Spacer(Modifier.weight(1f, fill = false))
        Divider(color = Dsh.divider, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
        DrawerItem(Icons.Filled.HelpOutline, "Help & About") { onSelect("help & about") }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun DrawerItem(icon: ImageVector, title: String, selected: Boolean = false, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Dsh.sidebarSelected else Color.Transparent, label = "drawer-item")
    val fg by animateColorAsState(if (selected) Dsh.orange else Dsh.text, label = "drawer-label")
    Row(
        Modifier.fillMaxWidth().height(47.dp).clip(RoundedCornerShape(12.dp)).background(bg).clickable(onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(23.dp))
        Text(title, color = fg, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.padding(start = 15.dp))
    }
}

@Composable
private fun RecentDrawerItem(title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 7.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFFF6F4F1))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.ChatBubbleOutline, null, tint = Dsh.hint, modifier = Modifier.size(21.dp))
        Text(title, color = Dsh.text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 11.dp))
        Icon(Icons.Filled.MoreVert, null, tint = Dsh.hint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun BottomNav(selected: Page, onSelect: (Page) -> Unit) {
    val items = listOf(
        Triple(Page.Home, "Chat", Icons.Outlined.ChatBubbleOutline),
        Triple(Page.Modules, "Modules", Icons.Filled.Widgets),
        Triple(Page.Settings, "Settings", Icons.Filled.Settings)
    )
    Row(
        Modifier.fillMaxWidth().background(Dsh.bg).navigationBarsPadding().height(66.dp)
            .border(BorderStroke(0.6.dp, Dsh.divider)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (destination, label, icon) ->
            val active = selected == destination
            val tint by animateColorAsState(if (active) Dsh.orange else Dsh.hint, label = "nav-$label")
            Column(
                Modifier.weight(1f).fillMaxHeight().clickable { onSelect(destination) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(3.dp))
                Text(label, color = tint, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                if (active) Box(Modifier.padding(top = 3.dp).width(36.dp).height(2.dp).clip(CircleShape).background(Dsh.orange))
            }
        }
    }
}

@Composable
private fun SurfaceCard(modifier: Modifier = Modifier, radius: androidx.compose.ui.unit.Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(radius)).background(Dsh.card).border(1.dp, Dsh.divider, RoundedCornerShape(radius)),
        content = content
    )
}

@Composable
private fun ActionButton(
    title: String,
    modifier: Modifier = Modifier,
    destructive: Boolean,
    icon: ImageVector,
    onClick: () -> Unit,
    filled: Boolean = false
) {
    val bg = when {
        filled && !destructive -> Dsh.button
        destructive -> Dsh.deleteBg
        else -> Color(0xFFF8F6F3)
    }
    val fg = when {
        filled && !destructive -> Color.White
        destructive -> Dsh.deleteText
        else -> Dsh.text
    }
    Row(
        modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).background(bg)
            .then(if (!filled && !destructive) Modifier.border(1.dp, Dsh.border, RoundedCornerShape(12.dp)) else Modifier)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun IconButtonDsh(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    size: Int = 40,
    tint: Color = Dsh.text
) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size((size * 0.58f).dp))
    }
}
