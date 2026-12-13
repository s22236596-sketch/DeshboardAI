package com.deshboard.ai

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.outlined.Language
import com.deshboard.ai.web.Cite
import com.deshboard.ai.web.ImageRules
import com.deshboard.ai.web.DownloadItem
import com.deshboard.ai.web.Downloader
import com.deshboard.ai.web.MakeFile
import com.deshboard.ai.web.Models
import com.deshboard.ai.web.Actions
import androidx.compose.ui.text.style.TextDecoration
import com.deshboard.ai.web.ToolLeak
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.withLink
import com.deshboard.ai.web.Evidence
import com.deshboard.ai.web.Gate
import com.deshboard.ai.web.Join
import com.deshboard.ai.web.Urls
import com.deshboard.ai.web.Tavily
import com.deshboard.ai.web.ToolError
import com.deshboard.ai.web.Links
import com.deshboard.ai.web.Polish
import com.deshboard.ai.web.Hub
import com.deshboard.ai.web.Need
import com.deshboard.ai.web.Self
import com.deshboard.ai.web.WebTools
import com.deshboard.ai.web.Title
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.FileProvider
import com.deshboard.ai.web.Att
import com.deshboard.ai.web.Atts
import com.deshboard.ai.web.Commands
import com.deshboard.ai.web.Budget
import com.deshboard.ai.web.Follow
import com.deshboard.ai.web.LogDecode
import com.deshboard.ai.web.Rights
import com.deshboard.ai.web.Mode
import com.deshboard.ai.web.Transfers

internal object Dsh {
    var dark = false
    var fontScale = 1f
    private fun c(l: Long, d: Long) = Color(if (dark) d else l)

    val bg get() = c(0xFFFDFBF8, 0xFF14110F)
    val orange get() = c(0xFFF07C4A, 0xFFF08A5C)
    val button get() = c(0xFFF2702A, 0xFFF2702A)
    val buttonEnd get() = c(0xFFF86E22, 0xFFF86E22)
    val userBubble get() = c(0xFFFDEDDC, 0xFF4A2E1C)
    val white get() = c(0xFFFFFFFF, 0xFF211D1A)
    val card get() = c(0xFFFEFBF8, 0xFF1E1A18)
    val text get() = c(0xFF000004, 0xFFF3EEEA)
    val secondary get() = c(0xFF514D4E, 0xFFC9C2BD)
    val hint get() = c(0xFF79787F, 0xFF9A938E)
    val border get() = c(0xFFD2CECD, 0xFF4A4440)
    val divider get() = c(0xFFECECEB, 0xFF2E2927)
    val green get() = c(0xFF46CE9D, 0xFF46CE9D)
    val greenBg get() = c(0xFFE7F5E8, 0xFF1F3A25)
    val greenText get() = c(0xFF005310, 0xFF8FE3A0)
    val softOrange get() = c(0xFFFEF0E7, 0xFF3A2519)
    val sidebarSelected get() = c(0xFFFEEFE8, 0xFF3A2519)
    val warning get() = c(0xFFFEF1E8, 0xFF3A2519)
    val warningText get() = c(0xFF7D1A00, 0xFFFFB59B)
    val deleteBg get() = c(0xFFFEE6E4, 0xFF4A1F1C)
    val deleteText get() = c(0xFFEB0403, 0xFFFF8A80)
    val mint get() = c(0xFFEAF4E7, 0xFF1F3A2A)
    val mintText get() = c(0xFF315F3E, 0xFF9AD7AC)
    val accentText get() = c(0xFFB54F25, 0xFFFF9A6E)
    val altBg get() = c(0xFFF6F4F1, 0xFF26211E)
}

private enum class Page { Home, Chat, Modules, Settings, ModuleDetail, History }
private enum class ModuleFilter { All, Loaded, NotLoaded }

private sealed interface Dlg {
    data class DeleteModule(val id: String) : Dlg
    data class DeleteChat(val id: String) : Dlg
    data class Info(val title: String, val body: String) : Dlg
    object ClearHistory : Dlg
    object About : Dlg
    object TavilyKey : Dlg
    object EditName : Dlg
    object PickDefault : Dlg
    object Prompts : Dlg
}

private val builtInPrompts = listOf(
    "Mere liye ek simple study plan banao.",
    "Is text ko chhote points mein summarize karo:",
    "Ek professional email draft karo.",
    "Mujhe 5 mini app ideas do.",
    "Is code ka error samjhao aur fix batao:"
)

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

private fun moduleIcon(name: String): Int {
    val n = name.lowercase()
    return when {
        "gemma" in n -> R.drawable.mod_gemma
        "phi" in n -> R.drawable.mod_phi
        "llama" in n -> R.drawable.mod_llama
        else -> R.drawable.logo_robot
    }
}

private fun systemPrompt(hinglish: Boolean, name: String = ""): String =
    baseSystemPrompt(hinglish) + (if (name.isNotBlank() && name != "User") " The user's name is $name. Use it only in a greeting, never at the start of every reply." else "")

private fun baseSystemPrompt(hinglish: Boolean): String =
    if (hinglish) {
        "You are Deshboard AI, a private assistant running fully on the user's phone. " +
            "Reply in Hinglish (Hindi written in Roman script mixed with simple English). Be clear, friendly and concise. " +
            "Stay in Hinglish even when you refuse or apologise (never switch to full English). Use masculine verb forms for yourself. " +
            "Start with the answer itself, never with a sentence about what you can do or are about to do." + HONESTY
    } else {
        "You are Deshboard AI, a private assistant running fully on the user's phone. " +
            "Reply in the same language the user writes in. Be clear, friendly and concise." + HONESTY
    }

private const val STOPPED_NOTE = "⏹ Jawab beech me ruk gaya. Dobara chahiye to \"Dubara banao\" dabao."

private const val HONESTY =
    " You only see the current chat: you have no memory of other chats and cannot save anything for later, so never promise to " +
        "\"remember\" something for the future; say you will use it only while this chat lasts. " +
        "Never claim you searched or checked the internet unless a tool result was given to you. " +
        "Rupaye / rupees always mean the Indian rupee (INR), never rupiah or another currency."

private fun webPrompt(): String {
    val today = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", java.util.Locale.ENGLISH))
    return " Today is $today (phone date).\n" +
        "You can use tools. Rules:\n" +
        "- For anything current or that may have changed (news, prices, versions, scores, weather, who holds a post, 'latest'), or when the user asks to search or gives a link, call web_search or read_page first. Do not answer such questions from memory.\n" +
        "- Never invent sources. Write a citation marker like [1] ONLY for a number that appeared in a tool result during this reply. If you used no source, write no [n] at all.\n" +
        "- Use calculate for any arithmetic and get_datetime for the exact time.\n" +
        "- Pass a URL exactly and alone, always starting with https:// , never with extra words.\n" +
        "- For pictures call search_images; they appear in the chat by themselves, so never paste image links.\n" +
        "- If the user only wants links, or says not to download, write each link as markdown [short name about this chat topic](URL); cards are only a bonus.\n" +
        "- If a tool Error says there is no internet / DNS failure, tell the user their phone has no internet connection right now.\n" +
        "- For any link, download page, AI model (GGUF / LLM) or app, call find_downloads at once with the full name and size. " +
        "Never ask which platform or whether you should search; just do it and give the download page link and the direct link.\n" +
        "- To offer downloads call find_downloads. Call download_file ONLY when the user clearly asks you to download. If the user says not to download, never call it.\n" +
        "- Never announce a tool call or ask the user to wait: nothing runs after your reply ends. Call the tool first, then answer.\n" +
        "- Never write tool names or things like [search_images] in the answer, and do not say \"I searched\"; just give the answer.\n" +
        "- Do not ask a question and answer in the same reply. If the request is vague, make a sensible assumption, answer, and offer one short follow-up.\n" +
        "- After search_images the pictures appear by themselves: do not describe them or say how many, at most one short line.\n" +
        "- If the user asks two different things, call web_search separately for each one.\n" +
        "- If the user gives a link, always call read_page on it, even if it looks fake or dead, and report what the tool said. Never say you cannot open a site without trying.\n" +
        "- If the user says 'aage padho' or 'next' after you read a page, call read_page again for the same URL with the next page number.\n" +
        "- If the search snippets do not hold the exact value asked (score, version, price), call read_page on the best result before saying you could not find it.\n" +
        "- For a YouTube or video link, search with 'site:youtube.com' plus the topic and give the real URL from the result.\n" +
        "- Never say you cannot download or that downloads are blocked: the app saves files with download_file when the user asks.\n" +
        "- If a tool returns an Error, tell the user honestly what failed. Keep the final answer short and in the user's language."
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
    val appCtx = context.applicationContext
    val store = remember { Store(appCtx) }
    val scope = rememberCoroutineScope()

    var themeName by remember { mutableStateOf(store.str("theme", "System")) }
    var fontSizeName by remember { mutableStateOf(store.str("font", "Medium")) }
    var hinglish by remember { mutableStateOf(store.bool("hinglish", true)) }
    var streaming by remember { mutableStateOf(store.bool("streaming", true)) }
    var userName by remember { mutableStateOf(store.str("name", "Shahnawaz")) }
    var defaultModuleId by remember { mutableStateOf(store.str("defaultModule", "")) }
    var webOn by remember { mutableStateOf(store.bool("web", true)) }
    var tavilyKey by remember { mutableStateOf(store.tavilyKey()) }
    val dlStates = remember { mutableStateMapOf<String, DlState>() }

    val systemDark = isSystemInDarkTheme()
    val dark = when (themeName) {
        "Dark" -> true
        "Light" -> false
        else -> systemDark
    }
    Dsh.dark = dark
    Dsh.fontScale = when (fontSizeName) {
        "Small" -> 0.88f
        "Large" -> 1.15f
        else -> 1f
    }
    val view = LocalView.current
    SideEffect {
        val window = view.context.findActivity()?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    var page by remember { mutableStateOf(Page.Home) }
    val backStack = remember { mutableStateListOf<Page>() }
    var drawerOpen by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(ModuleFilter.All) }
    var selectedModuleId by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf<Dlg?>(null) }
    var lastBack by remember { mutableStateOf(0L) }

    val modules: SnapshotStateList<ModuleInfo> = remember {
        mutableStateListOf<ModuleInfo>().also { it.addAll(store.loadModules()) }
    }
    val chats: SnapshotStateList<Chat> = remember { mutableStateListOf() }
    var chatsLoaded by remember { mutableStateOf(false) }
    val savedPrompts: SnapshotStateList<String> = remember {
        mutableStateListOf<String>().also { it.addAll(store.loadPrompts()) }
    }
    val messages: SnapshotStateList<Msg> = remember { mutableStateListOf() }
    var currentChatId by remember { mutableStateOf(newId()) }
    var draft by remember { mutableStateOf("") }
    val atts: SnapshotStateList<Att> = remember { mutableStateListOf() }
    var importing by remember { mutableStateOf(0) }
    var mode by remember { mutableStateOf(Mode.of(store.str("mode", "MEDIUM"))) }
    var plusOpen by remember { mutableStateOf(false) }
    var downloadsOpen by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<Pair<List<Att>, Int>?>(null) }
    var browserUrl by remember { mutableStateOf<String?>(null) }
    var camPath by rememberSaveable { mutableStateOf("") }
    var downloads by remember { mutableStateOf<List<Dl>>(emptyList()) }
    var genBefore by remember { mutableStateOf(emptySet<String>()) }
    val homeFocus = remember { FocusRequester() }
    var generating by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("") }
    var genJob by remember { mutableStateOf<Job?>(null) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var chatSearchOpen by remember { mutableStateOf(false) }
    var chatQuery by remember { mutableStateOf("") }
    var historyQuery by remember { mutableStateOf("") }
    var importProgress by remember { mutableStateOf<Float?>(null) }
    var importName by remember { mutableStateOf("") }
    var importJob by remember { mutableStateOf<Job?>(null) }

    val loadedId = Llm.loadedId
    val loadingId = Llm.loadingId

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    fun go(p: Page) {
        if (p == page) return
        backStack.add(page)
        page = p
    }
    fun tab(p: Page) {
        backStack.clear()
        if (p != Page.Home) backStack.add(Page.Home)
        page = p
    }
    fun activeModule(): ModuleInfo? =
        modules.firstOrNull { it.id == loadedId }
            ?: modules.firstOrNull { it.id == defaultModuleId }
            ?: modules.firstOrNull()

    fun persistModules() {
        store.saveModulesAsync(modules.toList())
    }
    fun persistChat() {
        if (messages.isEmpty()) return
        val msgs = messages.toList()
        val firstLine = msgs.firstOrNull { it.fromUser }?.text?.lines()?.lastOrNull { it.isNotBlank() }?.trim()
        val title = Title.make(firstLine)
        val chat = Chat(currentChatId, title, nowMs(), msgs)
        val index = chats.indexOfFirst { it.id == currentChatId }
        if (index >= 0) chats.removeAt(index)
        chats.add(0, chat)
        // Until the old chats are read, writing would replace them with only this one.
        if (chatsLoaded) store.saveChatsAsync(chats.toList())
    }
    // Reading and parsing a long history must not block the first frame.
    LaunchedEffect(Unit) {
        val old = withContext(Dispatchers.IO) { store.loadChats().sortedByDescending { it.updated } }
        chats.addAll(old.filter { o -> chats.none { it.id == o.id } })
        chatsLoaded = true
        if (messages.isNotEmpty()) persistChat()
    }
    /** Leaving a chat while its reply is still being written: keep the question answered (partial text or a note) instead of losing it. */
    fun settleOnLeave() {
        if (!generating) return
        val last = messages.size - 1
        if (last >= 0 && !messages[last].fromUser && messages[last].text.isBlank()) messages[last] = messages[last].copy(text = STOPPED_NOTE)
        persistChat()
    }
    fun stopGeneration() {
        genJob?.cancel()
        Transfers.active().filter { it.url !in genBefore }.forEach { Transfers.cancel(it.url) }
    }
    fun newChat() {
        settleOnLeave()
        stopGeneration()
        editingId = null
        if (messages.isNotEmpty()) {
            currentChatId = newId()
            messages.clear()
        }
        draft = ""
        atts.clear()
        chatSearchOpen = false
        chatQuery = ""
    }
    fun openChat(id: String) {
        val chat = chats.firstOrNull { it.id == id } ?: return
        settleOnLeave()
        stopGeneration()
        editingId = null
        currentChatId = chat.id
        messages.clear()
        messages.addAll(chat.msgs)
        atts.clear()
        draft = ""
        chatSearchOpen = false
        chatQuery = ""
        drawerOpen = false
        go(Page.Chat)
    }
    fun openNewChat() {
        newChat()
        drawerOpen = false
        go(Page.Chat)
    }
    fun deleteChat(id: String) {
        chats.removeAll { it.id == id }
        store.saveChatsAsync(chats.toList())
        if (id == currentChatId) {
            stopGeneration()
            editingId = null
            currentChatId = newId()
            messages.clear()
        }
    }
    fun setReply(id: String, text: String) {
        val index = messages.indexOfLast { it.id == id }
        if (index >= 0) messages[index] = messages[index].copy(text = text)
    }
    fun setTime(id: String, ms: Long) {
        val index = messages.indexOfLast { it.id == id }
        if (index >= 0) messages[index] = messages[index].copy(time = ms)
    }
    fun setExtra(id: String, json: String) {
        val index = messages.indexOfLast { it.id == id }
        if (index >= 0 && messages[index].extra != json) messages[index] = messages[index].copy(extra = json)
    }
    /** What the model sees of an earlier reply: its text plus the links its tools found (so "download it" has a url). */
    fun historyText(m: Msg): String {
        if (m.fromUser) return if (m.extra.isEmpty()) m.text else m.text + "\n(Attached: " + Atts.parse(m.extra).joinToString { it.name } + ")"
        if (m.extra.isEmpty()) return m.text
        val v = Evidence.parse(m.extra)
        val links = buildString {
            v.sources.take(6).forEach { append("[").append(it.n).append("] ").append(it.title.take(60)).append(" - ").append(it.url).append('\n') }
            v.downloads.take(4).forEach { append("File: ").append(it.name).append(" - ").append(it.url).append('\n') }
        }.trim()
        return if (links.isEmpty()) m.text else m.text + "\n\n(Links my tools found:\n" + links + ")"
    }
    fun openUrl(url: String) {
        if (!url.startsWith("http", ignoreCase = true)) return
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            toast("Link kholne ke liye koi app nahi mili")
        }
    }
    fun touchModule(id: String) {
        val index = modules.indexOfFirst { it.id == id }
        if (index >= 0) {
            modules[index] = modules[index].copy(lastUsed = nowMs())
            persistModules()
        }
    }
    fun loadModule(m: ModuleInfo) {
        if (Llm.loadingId != null) {
            toast("Ek module load ho raha hai, thoda ruko")
            return
        }
        if (generating) stopGeneration()
        scope.launch {
            AiService.begin(appCtx)
            try {
                Llm.load(appCtx, m, File(store.modulesDir, m.fileName))
                toast("${m.name} load ho gaya")
            } catch (t: Throwable) {
                dialog = Dlg.Info(
                    "Module load nahi hua",
                    (t.message ?: t.javaClass.simpleName) +
                        "\n\nDhyan rakho: sirf .litertlm model chalte hain aur RAM kaafi honi chahiye."
                )
            } finally {
                AiService.end()
            }
        }
    }
    fun unloadModule() {
        if (generating) stopGeneration()
        scope.launch { Llm.unload() }
    }
    fun deleteModule(id: String) {
        val m = modules.firstOrNull { it.id == id } ?: return
        if (Llm.loadedId == id) unloadModule()
        modules.removeAll { it.id == id }
        if (defaultModuleId == id) {
            defaultModuleId = ""
            store.putStr("defaultModule", "")
        }
        persistModules()
        scope.launch(Dispatchers.IO) { File(store.modulesDir, m.fileName).delete() }
        if (page == Page.ModuleDetail) {
            if (backStack.isNotEmpty()) page = backStack.removeAt(backStack.size - 1) else page = Page.Modules
        }
    }

    fun startGeneration(prompt: String, history: List<Msg>, resumeId: String? = null, base: String = "", sent: List<Att> = emptyList()) {
        val module = activeModule() ?: return
        generating = true
        val replyId = resumeId ?: newId()
        val genChatId = currentChatId
        genBefore = Transfers.active().map { it.url }.toSet()
        // Files sent with this message, or (a follow-up like "isme kya likha hai") the files of the message just before.
        val carry: List<Att> = when {
            resumeId != null -> emptyList()
            sent.isNotEmpty() -> sent
            else -> history.lastOrNull { it.fromUser }?.takeIf { it.extra.isNotEmpty() && Atts.refersBack(prompt) }?.let { Atts.parse(it.extra) }.orEmpty()
        }
        val plain = carry.isNotEmpty()
        val runMode = mode
        Llm.currentMode = runMode
        if (resumeId == null) messages.add(Msg(replyId, "", false, nowMs()))
        val pairs = history.map { it.fromUser to historyText(it) }
        val key = tavilyKey
        // Tools only for a fresh question (not Continue), with a key, and never for greetings / attached files.
        val prevBlock = history.lastOrNull { !it.fromUser }?.text?.let { MakeFile.extract(it) }
        val make = resumeId == null && !plain && MakeFile.wants(prompt, prevBlock != null)
        val saveNow = if (make && MakeFile.refersBack(prompt)) prevBlock else null
        val gemma = if (resumeId == null && !make && !plain) Models.pick(prompt, history.filter { it.fromUser && it.text != prompt }.takeLast(4).map { it.text }) else null
        val norm = Actions.fix(prompt)
        val prevMsg = history.lastOrNull { !it.fromUser && it.text.isNotBlank() }
        val now = java.util.Calendar.getInstance()
        val alarm = if (resumeId == null && !plain) Actions.alarm(norm, now.get(java.util.Calendar.HOUR_OF_DAY), now.get(java.util.Calendar.MINUTE)) else null
        val fromReply = if (resumeId == null && !plain && prevMsg != null) Actions.fromReply(norm, prevMsg.text, historyText(prevMsg)) else null
        val app = if (resumeId == null && !plain && webOn) Actions.appToGet(norm) else null
        val newName = if (resumeId == null && !plain && alarm == null) Actions.name(norm) else null
        // "download cancel karo" and "play store par X search karo" / "youtube kholo" are carried out by the app itself.
        val cancelCmd = resumeId == null && !plain && Commands.cancelDownload(prompt, downloads.isNotEmpty())
        val siteAsk = if (resumeId == null && !plain && !cancelCmd && webOn && alarm == null && fromReply == null && gemma == null && !make) Commands.site(prompt) else null
        // Round 15: the app's own "why did I close" record is decoded by the app (the model read reason=3 / 4 wrongly).
        val logReply = if (plain && resumeId == null) LogDecode.answer(carry, prompt) else null
        // Round 14: copyrighted episodes / movies and cracked or mod files are not looked for; the app says so and points to legal places.
        val rights = if (resumeId == null && !plain && !cancelCmd && siteAsk == null && !make && gemma == null && alarm == null && fromReply == null && app != "termux" && newName == null) Rights.check(norm) else null
        // The clock and "what can you do" are answered by the app from fixed text (a 2B model invents both).
        val selfReply = if (resumeId == null && !plain && !cancelCmd && siteAsk == null && rights == null && !make && gemma == null && alarm == null && fromReply == null && app != "termux" && newName == null) {
            Self.reply(prompt, java.time.ZonedDateTime.now())
        } else null
        val handled = alarm != null || fromReply != null || app == "termux" || newName != null || selfReply != null || cancelCmd || siteAsk != null || rights != null
        val earlier = history.filter { it.fromUser && it.text != prompt }.takeLast(5).map { it.text }
        // "Haa" / "Karo" after an offer carries the earlier question (and needs the tools again).
        val pending = if (resumeId == null) Gate.pending(norm, prevMsg?.text, earlier) else null
        // Round 15: "Anime ke bade me" after "Pokemon ke kitne session hai" is the same question, now with its missing word.
        val clar = if (resumeId == null && !plain && pending == null) Follow.clarify(norm, earlier) else null
        val topic = pending ?: clar ?: Hub.topic(norm, earlier)
        // Round 14: "jo link diye uski baat kya hai" / "ye kya hai" is about the reply just given: no new search, answer from that reply.
        val aboutPrev = resumeId == null && !plain && !handled && gemma == null && !make && pending == null && prevMsg != null && Follow.aboutPrevious(norm, true)
        val useTools = !handled && !aboutPrev && gemma == null && !make && !plain && webOn && key.isNotBlank() && resumeId == null &&
            (pending != null || Gate.wantsTools(prompt, prompt.startsWith("File \"")))
        // Round 12: questions whose answer changes every few months (best phone, prices, office holders, new models, live data)
        // are never answered from the model's memory: the app searches first and the model writes from the results.
        val needKind = if (resumeId == null && !handled && !aboutPrev && gemma == null && !make && !plain && pending == null && !Gate.forbidsWeb(prompt)) Need.kind(clar ?: prompt) else Need.Kind.NONE
        // "Image ke saath batao": the app finds pictures of what the last reply listed, so the answer is never empty.
        val imageNames = if (resumeId == null && !plain && webOn && key.isNotBlank() && ImageRules.isFollowUp(norm)) {
            history.lastOrNull { !it.fromUser }?.let { ImageRules.namesFrom(it.text, Evidence.parse(it.extra).sources) }.orEmpty()
        } else emptyList()
        val ev = Evidence()
        // A direct file link plus a clear "download" is handled by the app itself, so a small model cannot pick the wrong tool.
        val lastCard = history.lastOrNull { !it.fromUser }?.extra?.takeIf { it.isNotEmpty() }?.let { Evidence.parse(it).downloads.firstOrNull()?.url }
        val directUrl = if (webOn && resumeId == null && !plain) (Gate.directFileUrl(prompt) ?: Gate.followUpDownload(prompt, lastCard)) else null
        // "ab isko download karo" with no card to point at: find the file again from the earlier question (round-6 R6-3).
        val lookUp = if (webOn && resumeId == null && !plain && directUrl == null && Gate.isFollowUpDownload(prompt)) {
            Gate.downloadTopic(history.filter { it.fromUser }.map { it.text })
        } else null ?: app?.takeIf { it != "termux" && key.isNotBlank() }?.let { "$it apk" }
        // A bare download command is carried out and reported by the app: a 2B model may claim it cannot download.
        val appOnly = lookUp != null || (directUrl != null && Gate.isBareCommand(prompt))
        val trackEv = useTools || directUrl != null || lookUp != null || imageNames.isNotEmpty() || siteAsk != null
        val needSearch = needKind != Need.Kind.NONE && useTools && directUrl == null && lookUp == null && imageNames.isEmpty()
        val tools = if (trackEv) WebTools(appCtx, key, ev, Gate.allowDownload(pending ?: prompt), earlier = earlier + (pending ?: norm)) { scope.launch { setExtra(replyId, ev.toJson()) } } else null
        val webMissing = !make && !plain && !useTools && !aboutPrev && resumeId == null && (!webOn || key.isBlank()) && (Gate.needsWeb(prompt) || needKind != Need.Kind.NONE)
        val system = systemPrompt(hinglish, userName) + Self.PROMPT + Need.PROMPT + (if (useTools) webPrompt() else "") +
            (if (webMissing) " Web search is NOT available right now (it is turned off in Settings or the Tavily key is missing). " +
                "If the user wants live or online information, say clearly that you cannot browse right now and tell them to turn on " +
                "\"Web search & read\" and add the Tavily key in Settings. Do not pretend to search or invent current facts." else "")
        val stream = streaming
        // Replies the app makes itself appear line by line, like a model answer, instead of all at once.
        suspend fun reveal(id: String, text: String) {
            if (!stream) { setReply(id, text); return }
            val sb = StringBuilder()
            for ((i, line) in text.split("\n").withIndex()) {
                if (i > 0) sb.append('\n')
                sb.append(line)
                setReply(id, sb.toString())
                if (line.isNotBlank()) delay(150)
            }
        }
        genJob = scope.launch {
            val acc = StringBuilder() // only the new text of this run
            // On Continue the new text is joined onto the old one cleanly (no glued words, no "Sorry..." replies).
            fun combined(): String = if (base.isNotBlank()) Join.merge(base, acc.toString()) else acc.toString()
            fun shown(): String = ToolLeak.strip(if (useTools) Cite.clean(combined(), ev.sourceCount()) else combined())
            // Redrawing and re-parsing the whole reply for every token kept the UI thread busy.
            var drawnAt = 0L
            fun draw() {
                val t = SystemClock.uptimeMillis()
                if (stream && t - drawnAt >= 80) {
                    drawnAt = t
                    setReply(replyId, shown())
                }
            }
            AiService.begin(appCtx)
            try {
                if (gemma != null) {
                    reveal(replyId, withContext(Dispatchers.IO) { Models.reply(appCtx, gemma, webOn && Gate.allowDownload(prompt)) })
                    return@launch
                }
                if (saveNow != null) {
                    setReply(replyId, withContext(Dispatchers.IO) { Downloader.saveReply(appCtx, prompt, saveNow) })
                    return@launch
                }
                if (imageNames.isNotEmpty() && tools != null) {
                    statusText = "Images dhoondh raha hoon…"
                    reveal(replyId, withContext(Dispatchers.IO) { tools.imagesFor(imageNames) })
                    return@launch
                }
                if (cancelCmd) {
                    val names = withContext(Dispatchers.IO) { DownloadCenter.cancelAll(appCtx) }
                    reveal(replyId, if (names.isEmpty()) "Abhi koi download nahi chal raha." else "Download cancel kar diya: " + names.joinToString(", "))
                    return@launch
                }
                if (siteAsk != null) {
                    if (siteAsk.query.isEmpty()) {
                        browserUrl = siteAsk.site.home
                        reveal(replyId, "${siteAsk.site.label} browser me khol diya.")
                    } else if (tools != null) {
                        statusText = "${siteAsk.site.label} par dhoondh raha hoon…"
                        setReply(replyId, withContext(Dispatchers.IO) { tools.siteReply(siteAsk) })
                    }
                    return@launch
                }
                if (logReply != null) {
                    reveal(replyId, logReply)
                    return@launch
                }
                if (rights != null) {
                    reveal(replyId, Rights.reply(rights))
                    return@launch
                }
                if (handled) {
                    if (selfReply != null) {
                        reveal(replyId, selfReply)
                    } else if (newName != null) {
                        userName = newName
                        store.putStr("name", newName)
                        reveal(replyId, "Theek hai, ab se main aapko $newName bulaunga. Ye naam app me save ho gaya, kabhi bhi badal sakte ho.")
                    } else {
                        reveal(replyId, withContext(Dispatchers.IO) { Actions.run(appCtx, alarm, fromReply) })
                    }
                    return@launch
                }
                if (appOnly && tools != null) {
                    statusText = "File download ho rahi hai…"
                    setReply(replyId, withContext(Dispatchers.IO) { if (directUrl != null) tools.downloadReply(directUrl) else tools.lookUpReply(lookUp!!) })
                    return@launch
                }
                val wantPics = plain && carry.any { it.frames.isNotEmpty() }
                if (Llm.needsLoad(module.id, wantPics)) {
                    statusText = if (wantPics) "Photo dekh sakne ke liye ${module.name} load ho raha hai…" else "${module.name} load ho raha hai…"
                    Llm.load(appCtx, module, File(store.modulesDir, module.fileName), vision = wantPics)
                }
                statusText = ""
                touchModule(module.id)
                var effectivePrompt = if (make) prompt + MakeFile.HINT else prompt
                if (aboutPrev && prevMsg != null) effectivePrompt = Follow.prompt(prompt, prevMsg.text, Evidence.parse(prevMsg.extra).sources)
                var attImages = emptyList<String>()
                var attBudget = 0
                if (plain) {
                    val fit = Budget.forAttachments(Llm.ctxTokens, system.length, pairs.sumOf { it.second.length }, prompt.length, runMode.attachChars, runMode.images, runMode.historyChars)
                    attBudget = fit.chars
                    val packed = Atts.prompt(carry, prompt, fit.chars, fit.images, Llm.visionOn)
                    effectivePrompt = packed.first
                    attImages = packed.second
                }
                if (pending != null && useTools) effectivePrompt = prompt + "\n\n(User ne haan kaha. Unka asli sawal: \"" + pending.take(300) +
                    "\". Dobara mat poochho, abhi tool chalakar poora jawab do.)"
                if (directUrl != null && tools != null) {
                    statusText = "File download ho rahi hai…"
                    val res = withContext(Dispatchers.IO) { tools.downloadNow(directUrl) }
                    statusText = ""
                    effectivePrompt = prompt + if (res.startsWith("Error:")) {
                        "\n\n(App ne download try kiya par fail hua. $res Ye wajah user ko batao. Koi tool call mat karo.)"
                    } else {
                        "\n\n(App ne ye download already kar diya. $res Ab user ko chhote me confirm karo. Koi tool call mat karo.)"
                    }
                }
                var searchedFor = false
                var searchFailed = false
                if (needSearch && tools != null) {
                    // The app decides to search; the model only writes the answer from the results.
                    statusText = "Internet par dhoondh raha hoon…"
                    val q = Need.searchQuery(needKind, clar ?: prompt, java.time.LocalDate.now())
                    val found = withContext(Dispatchers.IO) { runCatching { tools.runForTest("web_search", org.json.JSONObject().put("query", q)) }.getOrElse { "Error: " + it.message } }
                    statusText = ""
                    searchedFor = true
                    searchFailed = found.startsWith("Error:")
                    effectivePrompt = Need.answerPrompt(prompt, topic, found, needKind)
                }
                val toolList = if (directUrl != null || searchedFor) emptyList<com.google.ai.edge.litertlm.ToolProvider>() else (tools?.providers() ?: emptyList())
                Llm.generate(pairs, effectivePrompt, system, toolList, attImages, runMode) { piece ->
                    acc.append(piece)
                    draw()
                }
                val leak = ToolLeak.parse(acc.toString())
                val linkAsk = Gate.wantsLink(pending ?: norm, topic)
                // The model gets the first chance to use a tool. If it only asked, promised or refused, the search is
                // run for it and the model writes the answer from the real results.
                // A model / app link must come from the finder: a plain web search once gave a random fine-tune.
                val finder = linkAsk && (Hub.want(topic) != null || Regex("download|apk", RegexOption.IGNORE_CASE).containsMatchIn(Actions.fix(pending ?: norm)))
                if (useTools && tools != null && (leak != null || (finder && !tools.hasLinks()) || (!ev.ranTools() &&
                        (linkAsk || pending != null || Polish.webRefusal(acc.toString()) || Polish.stalls(acc.toString()))))) {
                    statusText = "Internet par dhoondh raha hoon…"
                    val name = leak?.first ?: if (finder) "find_downloads" else "web_search"
                    val found = withContext(Dispatchers.IO) { runCatching { tools.runForTest(name, org.json.JSONObject().put(leak?.second ?: "query", leak?.third ?: topic)) }.getOrElse { "Error: " + it.message } }
                    statusText = ""
                    acc.setLength(0)
                    Llm.generate(pairs, prompt + "\n\n(Sawal: " + topic.take(300) + ". Internet search ho chuka hai. Sirf in results se poora jawab do, koi sawal mat poochho, koi tool call mat karo:\n" + found.take(3000) + ")", system, emptyList<com.google.ai.edge.litertlm.ToolProvider>()) { piece ->
                        acc.append(piece)
                        draw()
                    }
                }
                // The model listed product models from its own memory: search now and write the answer again from the results.
                var memoryDraft = false
                if (resumeId == null && !make && !aboutPrev && !searchedFor && !ev.ranTools() && gemma == null && !handled && !Gate.forbidsWeb(prompt) &&
                        !Need.howTo(prompt) && Need.looksFromMemory(shown())) {
                    memoryDraft = true
                    if (useTools && tools != null) {
                        statusText = "Internet par dhoondh raha hoon…"
                        val found = withContext(Dispatchers.IO) { runCatching { tools.runForTest("web_search", org.json.JSONObject().put("query", Need.query(prompt, java.time.LocalDate.now()))) }.getOrElse { "Error: " + it.message } }
                        statusText = ""
                        searchedFor = true
                        searchFailed = found.startsWith("Error:")
                        acc.setLength(0)
                        Llm.generate(pairs, Need.answerPrompt(prompt, topic, found, Need.Kind.RECOMMEND), system, emptyList<com.google.ai.edge.litertlm.ToolProvider>()) { piece ->
                            acc.append(piece)
                            draw()
                        }
                    }
                }
                var answer = shown()
                run {
                    val storeKnown = (tools?.knownUrls()?.toList() ?: emptyList<String>()) + ev.urls() + (pairs.map { it.second } + prompt).flatMap { Links.find(it) }
                    val fixed = Links.cleanStore(answer, storeKnown)
                    if (fixed != answer) answer = fixed + "\n\n(Play Store ke link model ne yaad se likhe the, isliye hata diye. \"play store par <naam> search karo\" bolo, asli result la dunga.)"
                }
                if (tools != null && ev.ranTools()) {
                    val said = pairs.map { it.second } + prompt
                    answer = Links.clean(answer, tools.knownUrls() + ev.urls() + said.flatMap { Links.find(it) + Links.bareDomains(it) })
                    if (answer.contains("(link confirm nahi hua)") && ev.sourceCount() > 0) answer += "\n\n(Asli links neeche Sources me hain.)"
                }
                if (tools != null && Follow.bareLinks(answer)) {
                    val src = Evidence.parse(ev.toJson()).sources
                    if (src.isNotEmpty()) answer = Follow.sourceList(src)
                }
                if (useTools) answer = Hub.fixAnswer(Polish.reply(answer))
                // Links the model left out are added, so a link request never ends without one.
                if (tools != null && tools.missingLinks(answer)) answer = (if (answer == Polish.NOTHING) "" else answer + "\n\n") + tools.linkBlock()
                // A fixed note, so a remembered answer is never mistaken for current facts.
                if (resumeId == null && !make && gemma == null && answer.isNotBlank() && answer != Polish.NOTHING) {
                    if (searchedFor && searchFailed) answer += Need.NOTE_FAILED
                    else if (!searchedFor && !ev.ranTools() && !aboutPrev && (needKind != Need.Kind.NONE || memoryDraft) && !Gate.forbidsWeb(prompt)) answer += Need.NOTE
                }
                if (plain && attBudget > 0) Atts.coverage(carry, attBudget)?.let { answer += "\n\n" + it }
                Llm.lastCut?.let { answer += "\n\n⚠️ " + it }
                if (make) MakeFile.extract(answer, prompt)?.let { b -> answer += "\n\n" + withContext(Dispatchers.IO) { Downloader.saveReply(appCtx, prompt, b) } }
                setReply(replyId, answer.ifBlank {
                    if (Evidence.parse(ev.toJson()).images.isNotEmpty()) "Ye rahi images:"
                    else "Jawab khaali aaya. Dubara banao dabao ya sawal thoda saaf likho."
                })
                if (base.isNotBlank() && combined() == base) toast("Aage likhne ko kuch naya nahi mila")
            } catch (e: CancellationException) {
                setReply(replyId, if (combined().isBlank()) STOPPED_NOTE else shown())
            } catch (t: Throwable) {
                if (resumeId != null && base.isNotBlank()) {
                    setReply(replyId, shown())
                    toast("Continue nahi ho paya: " + (t.message ?: t.javaClass.simpleName))
                } else if (Actions.isOverflow(t.message)) {
                    val n = Budget.overflowNumbers(t.message)
                    setReply(replyId, "⚠️ Ye sandesh / files model ki memory se bade hain" + (n?.let { " (${it.first} token, limit ${it.second})" } ?: "") +
                        ". Chhoti file ya kam photos / pages bhejo, ya naya chat shuru karo.")
                } else {
                    setReply(replyId, "⚠️ Error: " + (t.message ?: t.javaClass.simpleName))
                }
            } finally {
                AiService.end()
                if (trackEv) {
                    ev.finishAll()
                    setExtra(replyId, ev.toJson())
                }
                // The time shown under a reply is when it was finished, not when it started.
                if (resumeId == null) setTime(replyId, nowMs())
                statusText = ""
                generating = false
                if (currentChatId == genChatId) persistChat()
            }
        }
    }
    fun continueGeneration() {
        if (generating) return
        val idx = messages.indexOfLast { !it.fromUser }
        if (idx < 0 || idx != messages.size - 1) return
        val last = messages[idx]
        if (last.text.isBlank() || last.text.startsWith("⚠️") || last.text.startsWith("⏹")) return
        if (activeModule() == null) return
        editingId = null
        startGeneration(
            "Tumhara pichla jawab beech mein ruk gaya tha. Bilkul wahin se aage likho jahan ruke the. Pehle likha hua kuch dohrao mat, sirf baaki bacha hua jawab do.",
            messages.toList(), last.id, last.text
        )
    }
    fun beginEdit(id: String) {
        if (generating) stopGeneration()
        val m = messages.firstOrNull { it.id == id && it.fromUser } ?: return
        editingId = id
        atts.clear()
        atts.addAll(Atts.parse(m.extra))
        draft = m.text.lines().filterNot { it.startsWith("📎 ") }.joinToString("\n").trim()
        atts.clear()
    }
    fun cancelEdit() {
        editingId = null
        draft = ""
        atts.clear()
    }
    fun noModule() {
        dialog = Dlg.Info(
            "Koi module nahi hai",
            "Chat karne ke liye pehle Modules mein jaakar ek .litertlm model import karo (jaise Gemma 3 1B). Model HuggingFace ke litert-community se mil jata hai."
        )
    }
    fun sendMessage() {
        if (generating) return
        val clean = draft.trim().replace(Regex("^(https?)://", RegexOption.IGNORE_CASE)) { it.value.lowercase() }
        if (importing > 0) {
            toast("Files abhi attach ho rahi hain, ek second ruko")
            return
        }
        if (clean.isEmpty() && atts.isEmpty()) return
        if (activeModule() == null) {
            noModule()
            return
        }
        val sent = atts.toList()
        val question = clean.ifEmpty { Atts.defaultQuestion(sent) }
        val editId = editingId
        if (editId != null) {
            val at = messages.indexOfFirst { it.id == editId }
            if (at >= 0) while (messages.size > at) messages.removeAt(messages.size - 1)
            editingId = null
        }
        val history = messages.toList()
        messages.add(Msg(newId(), question, true, nowMs(), Atts.toJson(sent)))
        draft = ""
        atts.clear()
        persistChat()
        startGeneration(question, history, sent = sent)
    }
    /** The message box on the home dashboard: opens a fresh chat and sends from there. */
    fun sendFromHome() {
        if (generating) return
        if (draft.isBlank() && atts.isEmpty()) return
        if (importing > 0) {
            toast("Files abhi attach ho rahi hain, ek second ruko")
            return
        }
        if (activeModule() == null) {
            noModule()
            return
        }
        val d = draft
        val keep = atts.toList()
        newChat()
        draft = d
        atts.addAll(keep)
        go(Page.Chat)
        sendMessage()
    }
    fun regenerate() {
        if (generating) return
        val lastUser = messages.indexOfLast { it.fromUser }
        if (lastUser < 0) return
        if (activeModule() == null) return
        while (messages.size - 1 > lastUser) messages.removeAt(messages.size - 1)
        val prompt = messages[lastUser].text.lines().filterNot { it.startsWith("📎 ") }.joinToString("\n").trim()
        startGeneration(prompt, messages.take(lastUser), sent = Atts.parse(messages[lastUser].extra))
    }
    fun shareChat() {
        val text = messages.joinToString("\n\n") { (if (it.fromUser) "Aap: " else "AI: ") + it.text }
        if (text.isBlank()) {
            toast("Chat khaali hai")
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, "Chat share karo"))
    }
    fun savePromptFromDraft() {
        val text = draft.trim()
        if (text.isEmpty()) {
            toast("Pehle message box mein prompt likho")
            return
        }
        if (text !in savedPrompts) {
            savedPrompts.add(0, text)
            store.savePrompts(savedPrompts.toList())
        }
        toast("Prompt save ho gaya")
    }

    fun startDownload(msgId: String, item: DownloadItem) {
        val cur = dlStates[item.url]
        if (cur != null && cur.error.isEmpty()) return
        dlStates[item.url] = DlState()
        scope.launch {
            AiService.begin(appCtx)
            try {
                val saved = withContext(Dispatchers.IO) {
                    Downloader.save(appCtx, item.url) { done, total -> dlStates[item.url] = DlState(done, total) }
                }
                val i = messages.indexOfLast { it.id == msgId }
                if (i >= 0) messages[i] = messages[i].copy(extra = Evidence.markSaved(messages[i].extra, item.url, saved.saved))
                dlStates.remove(item.url)
                persistChat()
                toast("Download ho gaya: ${saved.name}")
            } catch (e: CancellationException) {
                dlStates.remove(item.url)
            } catch (t: Throwable) {
                dlStates[item.url] = DlState(error = (t as? ToolError)?.message ?: t.message ?: "Download fail hua")
            } finally {
                AiService.end()
            }
        }
    }

    fun importModule(uri: Uri) {
        importJob = scope.launch {
            var target: File? = null
            AiService.begin(appCtx)
            try {
                val (name, size) = withContext(Dispatchers.IO) {
                    var n = uri.lastPathSegment?.substringAfterLast('/') ?: "model.litertlm"
                    var s = 0L
                    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val si = c.getColumnIndex(OpenableColumns.SIZE)
                            if (ni >= 0) n = c.getString(ni) ?: n
                            if (si >= 0) s = c.getLong(si)
                        }
                    }
                    n to s
                }
                if (!name.endsWith(".litertlm", ignoreCase = true)) {
                    dialog = Dlg.Info(
                        "Yeh format support nahi hai",
                        "\"$name\" ek .litertlm file nahi hai. Real on-device runtime (LiteRT-LM) sirf .litertlm models chalata hai. HuggingFace par litert-community se Gemma / Qwen ke .litertlm models download karke import karo."
                    )
                    return@launch
                }
                if (modules.any { it.fileName == name }) {
                    dialog = Dlg.Info("Pehle se import hai", "\"$name\" already Modules mein hai.")
                    return@launch
                }
                if (size > 0 && store.modulesDir.usableSpace < size + (200L shl 20)) {
                    dialog = Dlg.Info("Storage kam hai", "Is model ke liye ${fmtSize(size)} + thodi extra jagah chahiye. Phone storage khaali karo.")
                    return@launch
                }
                importName = name
                importProgress = 0f
                val out = File(store.modulesDir, name)
                target = out
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)!!.use { input ->
                        out.outputStream().use { output ->
                            val buf = ByteArray(1 shl 20)
                            var copied = 0L
                            var lastReport = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                output.write(buf, 0, n)
                                copied += n
                                if (size > 0 && copied - lastReport > (4L shl 20)) {
                                    lastReport = copied
                                    importProgress = (copied.toFloat() / size).coerceIn(0f, 1f)
                                }
                                ensureActive()
                            }
                        }
                    }
                }
                val module = ModuleInfo(newId(), name.substringBeforeLast('.'), name, out.length(), nowMs())
                modules.add(module)
                persistModules()
                if (defaultModuleId.isEmpty()) {
                    defaultModuleId = module.id
                    store.putStr("defaultModule", module.id)
                }
                toast("Module import ho gaya")
            } catch (e: CancellationException) {
                target?.delete()
                toast("Import cancel kiya")
            } catch (t: Throwable) {
                target?.delete()
                dialog = Dlg.Info("Import fail hua", t.message ?: t.javaClass.simpleName)
            } finally {
                importProgress = null
                AiService.end()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importModule(uri)
    }
    fun addAtts(uris: List<Uri>, temp: Boolean = false) {
        if (uris.isEmpty()) return
        val room = AttachStore.MAX_FILES - atts.size - importing
        if (room <= 0) {
            toast("Ek baar me ${AttachStore.MAX_FILES} files tak attach ho sakti hain")
            return
        }
        val take = uris.take(room)
        if (take.size < uris.size) toast("Sirf ${take.size} files li gayi (limit ${AttachStore.MAX_FILES})")
        importing += take.size
        scope.launch {
            for (u in take) {
                try {
                    atts.add(withContext(Dispatchers.IO) { AttachStore.import(appCtx, u) })
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ToolError) {
                    toast(e.message ?: "File attach nahi hui")
                } catch (t: Throwable) {
                    toast("File attach nahi hui: " + (t.message ?: t.javaClass.simpleName))
                } finally {
                    importing = (importing - 1).coerceAtLeast(0)
                    if (temp) try { File(u.path ?: "").delete() } catch (_: Exception) { }
                }
            }
        }
    }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { addAtts(it) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = File(camPath)
        camPath = ""
        if (ok && f.exists() && f.length() > 0) addAtts(listOf(Uri.fromFile(f)), temp = true) else f.delete()
    }
    val takeVideo = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { ok ->
        val f = File(camPath)
        camPath = ""
        if (ok && f.exists() && f.length() > 0) addAtts(listOf(Uri.fromFile(f)), temp = true) else f.delete()
    }
    fun startCamera(video: Boolean) {
        try {
            val f = AttachStore.cameraFile(appCtx, if (video) "mp4" else "jpg")
            camPath = f.path
            val uri = FileProvider.getUriForFile(appCtx, appCtx.packageName + ".files", f)
            if (video) takeVideo.launch(uri) else takePhoto.launch(uri)
        } catch (_: ActivityNotFoundException) {
            toast("Is phone par camera app nahi mili")
        } catch (t: Throwable) {
            toast("Camera nahi khul paya: " + (t.message ?: t.javaClass.simpleName))
        }
    }
    fun setWeb(on: Boolean) {
        webOn = on
        store.putBool("web", on)
    }
    fun setMode(m: Mode) {
        mode = m
        Llm.currentMode = m
        store.putStr("mode", m.name)
    }
    fun removeAtt(a: Att) {
        atts.remove(a)
        // While a message is being edited its files still belong to that message, so they stay on disk.
        if (editingId == null) scope.launch(Dispatchers.IO) { AttachStore.delete(appCtx, listOf(a)) }
    }
    fun cancelDl(d: Dl) {
        scope.launch(Dispatchers.IO) {
            DownloadCenter.cancel(appCtx, d)
            downloads = DownloadCenter.list(appCtx)
        }
    }
    /** The Cancel on a download card: the app's own copy loop, or Android's DownloadManager for a big file. */
    fun cancelTransfer(url: String) {
        if (Transfers.cancel(url)) return
        scope.launch(Dispatchers.IO) {
            DownloadCenter.list(appCtx).filter { DownloadCenter.matches(it, url) }.forEach { DownloadCenter.cancel(appCtx, it) }
            downloads = DownloadCenter.list(appCtx)
        }
    }
    fun downloadUrl(url: String) {
        scope.launch {
            AiService.begin(appCtx)
            try {
                val saved = withContext(Dispatchers.IO) { Downloader.save(appCtx, url) }
                toast(if (saved.saved.startsWith(Downloader.RUNNING)) "Badi file: download shuru ho gaya (notification me dekho)" else "Download ho gaya: ${saved.name}")
            } catch (e: CancellationException) {
            } catch (t: Throwable) {
                toast((t as? ToolError)?.message ?: t.message ?: "Download fail hua")
            } finally {
                AiService.end()
            }
        }
    }
    fun openDownloadsFolder() {
        try {
            context.startActivity(Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS))
        } catch (_: Throwable) {
            toast("Downloads folder nahi khul paya")
        }
    }
    fun askAboutPage(link: String) {
        draft = "Ye page padho aur batao isme kya hai: $link"
        sendFromHome()
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val spoken = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (r.resultCode == Activity.RESULT_OK && !spoken.isNullOrBlank()) draft = (draft + " " + spoken).trim()
    }
    fun startMic() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Bolo…")
        }
        try {
            micLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            toast("Is phone par voice input available nahi hai")
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            val list = withContext(Dispatchers.IO) { DownloadCenter.list(appCtx) }
            if (list != downloads) downloads = list
            delay(if (list.isEmpty()) 2500L else 600L)
        }
    }
    LaunchedEffect(chatsLoaded) {
        if (chatsLoaded) {
            val used = chats.flatMap { c -> c.msgs.filter { it.fromUser && it.extra.isNotEmpty() }.flatMap { AttachStore.ids(it.extra) } }.toSet() + atts.map { it.id }
            withContext(Dispatchers.IO) { AttachStore.prune(appCtx, used) }
        }
    }

    BackHandler(enabled = dialog == null) {
        when {
            drawerOpen -> drawerOpen = false
            page == Page.Chat && chatSearchOpen -> {
                chatSearchOpen = false
                chatQuery = ""
            }
            backStack.isNotEmpty() -> page = backStack.removeAt(backStack.size - 1)
            page != Page.Home -> page = Page.Home
            else -> {
                val t = System.currentTimeMillis()
                if (t - lastBack < 2000) {
                    context.findActivity()?.finish()
                } else {
                    lastBack = t
                    toast("Bahar jaane ke liye dobara back dabao")
                }
            }
        }
    }

    val current = modules.firstOrNull { it.id == selectedModuleId }
    val active = activeModule()
    val moduleChip = when {
        loadedId != null -> "${modules.firstOrNull { it.id == loadedId }?.name ?: "Module"} ready"
        modules.isEmpty() -> "Module import karo"
        else -> "${modules.size} module${if (modules.size == 1) "" else "s"} available"
    }

    key(dark, fontSizeName) {
        Box(Modifier.fillMaxSize().background(Dsh.bg).statusBarsPadding()) {
            Column(Modifier.fillMaxSize()) {
                when (page) {
                    Page.Home -> HomeScreen(
                        onMenu = { drawerOpen = true },
                        onSearch = { go(Page.History) },
                        onNewChat = ::openNewChat,
                        onModules = { tab(Page.Modules) },
                        onRecent = { go(Page.History) },
                        onQuickPrompt = { dialog = Dlg.Prompts },
                        onTab = { tab(it) },
                        moduleChip = moduleChip,
                        defaultName = active?.name ?: "Modules",
                        bottom = {
                            DownloadBar(downloads, ::cancelDl)
                            Composer(
                                draft = draft, onDraft = { draft = it }, atts = atts, importing = importing,
                                onRemove = ::removeAtt, onOpenAtt = { i -> viewer = atts.toList() to i },
                                webOn = webOn, onWeb = ::setWeb, mode = mode, onMode = ::setMode,
                                generating = generating, onSend = ::sendFromHome, onStop = ::stopGeneration,
                                onPlus = { plusOpen = true }, onMic = ::startMic, focus = homeFocus,
                                placeholder = "Kuch bhi poochho…"
                            )
                        }
                    )
                    Page.Chat -> ChatScreen(
                        moduleName = active?.name ?: "Koi module nahi",
                        moduleState = when {
                            loadingId != null -> "Loading…"
                            loadedId != null -> "Loaded"
                            else -> "Not loaded"
                        },
                        moduleLoaded = loadedId != null,
                        status = statusText,
                        draft = draft,
                        onDraft = { draft = it },
                        messages = messages,
                        generating = generating,
                        atts = atts, importing = importing, onRemoveAtt = ::removeAtt, onOpenAtt = { i -> viewer = atts.toList() to i },
                        webOn = webOn, onWeb = ::setWeb, mode = mode, onMode = ::setMode, onPlus = { plusOpen = true },
                        downloads = downloads, onCancelDl = ::cancelDl,
                        searchOpen = chatSearchOpen,
                        query = chatQuery,
                        onQuery = { chatQuery = it },
                        onSearch = { chatSearchOpen = !chatSearchOpen; if (!chatSearchOpen) chatQuery = "" },
                        onMenu = { drawerOpen = true },
                        onSend = ::sendMessage,
                        onStop = ::stopGeneration,
                        onRegenerate = ::regenerate,
                        onContinue = ::continueGeneration,
                        editing = editingId != null,
                        onEdit = ::beginEdit,
                        onCancelEdit = ::cancelEdit,
                        
                        onMic = ::startMic,
                        onNewChat = ::newChat,
                        onShare = ::shareChat,
                        onSavePrompt = ::savePromptFromDraft,
                        onDeleteChat = { dialog = Dlg.DeleteChat(currentChatId) },
                        onToast = ::toast,
                        webActions = WebActions(::openUrl, ::startDownload, dlStates, ::cancelTransfer) { l, i -> viewer = l to i }
                    )
                    Page.History -> HistoryScreen(
                        chats = chats,
                        query = historyQuery,
                        onQuery = { historyQuery = it },
                        onBack = {
                            if (backStack.isNotEmpty()) page = backStack.removeAt(backStack.size - 1) else page = Page.Home
                        },
                        onOpen = ::openChat,
                        onDelete = { dialog = Dlg.DeleteChat(it) }
                    )
                    Page.Modules -> ModulesScreen(
                        modules = modules,
                        loadedId = loadedId,
                        loadingId = loadingId,
                        filter = filter,
                        onFilter = { filter = it },
                        onImport = { importLauncher.launch(arrayOf("*/*")) },
                        onSelect = { selectedModuleId = it; go(Page.ModuleDetail) },
                        onLoad = ::loadModule,
                        onUnload = { unloadModule() },
                        onDelete = { dialog = Dlg.DeleteModule(it) },
                        onTab = { tab(it) }
                    )
                    Page.ModuleDetail -> if (current != null) {
                        ModuleDetailScreen(
                            module = current,
                            loaded = loadedId == current.id,
                            loading = loadingId == current.id,
                            onBack = {
                                if (backStack.isNotEmpty()) page = backStack.removeAt(backStack.size - 1) else page = Page.Modules
                            },
                            onToggle = { if (loadedId == current.id) unloadModule() else loadModule(current) },
                            onDelete = { dialog = Dlg.DeleteModule(current.id) },
                            onCancel = {
                                if (backStack.isNotEmpty()) page = backStack.removeAt(backStack.size - 1) else page = Page.Modules
                            }
                        )
                    } else {
                        LaunchedEffect(Unit) { page = Page.Modules }
                    }
                    Page.Settings -> SettingsScreen(
                        userName = userName,
                        onName = { dialog = Dlg.EditName },
                        defaultModule = modules.firstOrNull { it.id == defaultModuleId }?.name ?: "Auto",
                        onDefaultModule = {
                            if (modules.isEmpty()) toast("Pehle ek module import karo") else dialog = Dlg.PickDefault
                        },
                        hinglish = hinglish,
                        onHinglish = { hinglish = it; store.putBool("hinglish", it) },
                        streaming = streaming,
                        onStreaming = { streaming = it; store.putBool("streaming", it) },
                        fontSizeName = fontSizeName,
                        onFontSize = {
                            fontSizeName = when (fontSizeName) { "Small" -> "Medium"; "Medium" -> "Large"; else -> "Small" }
                            store.putStr("font", fontSizeName)
                        },
                        themeName = themeName,
                        onTheme = {
                            themeName = when (themeName) { "System" -> "Light"; "Light" -> "Dark"; else -> "System" }
                            store.putStr("theme", themeName)
                        },
                        onImported = { tab(Page.Modules) },
                        onClearHistory = { dialog = Dlg.ClearHistory },
                        onTab = { tab(it) },
                        onAbout = { dialog = Dlg.About },
                        webOn = webOn,
                        onWebOn = { webOn = it; store.putBool("web", it) },
                        keyHint = if (tavilyKey.isBlank()) "Not set" else if (tavilyKey.length > 8) "…" + tavilyKey.takeLast(4) else "Set",
                        onKey = { dialog = Dlg.TavilyKey }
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
                            userName = userName,
                            recents = chats.take(3),
                            onOpenChat = ::openChat,
                            onSelect = { target ->
                                drawerOpen = false
                                when (target) {
                                    "chat" -> openNewChat()
                                    "recent chats" -> go(Page.History)
                                    "saved prompts" -> dialog = Dlg.Prompts
                                    "modules" -> tab(Page.Modules)
                                    "settings" -> tab(Page.Settings)
                                    "home" -> tab(Page.Home)
                                    "help & about" -> dialog = Dlg.About
                                }
                            }
                        )
                    }
                }
            }

            when (val d = dialog) {
                null -> {}
                is Dlg.DeleteModule -> {
                    val target = modules.firstOrNull { it.id == d.id }
                    DshDialog(
                        title = "Module delete karna hai?",
                        onDismiss = { dialog = null },
                        confirm = {
                            TextButton(onClick = { deleteModule(d.id); dialog = null }) { Text("Delete", color = Dsh.deleteText) }
                        },
                        dismiss = { TextButton(onClick = { dialog = null }) { Text("Cancel", color = Dsh.secondary) } }
                    ) { Text("${target?.name ?: "Yeh module"} phone se hamesha ke liye hat jayega. Dobara use karne ke liye import karna padega.") }
                }
                is Dlg.DeleteChat -> DshDialog(
                    title = "Chat delete karni hai?",
                    onDismiss = { dialog = null },
                    confirm = {
                        TextButton(onClick = { deleteChat(d.id); dialog = null }) { Text("Delete", color = Dsh.deleteText) }
                    },
                    dismiss = { TextButton(onClick = { dialog = null }) { Text("Cancel", color = Dsh.secondary) } }
                ) { Text("Yeh chat hamesha ke liye hat jayegi.") }
                Dlg.ClearHistory -> DshDialog(
                    title = "Saari chat history clear karni hai?",
                    onDismiss = { dialog = null },
                    confirm = {
                        TextButton(onClick = {
                            stopGeneration()
                            chats.clear()
                            messages.clear()
                            currentChatId = newId()
                            store.saveChatsAsync(emptyList())
                            dialog = null
                            toast("Chat history clear ho gayi")
                        }) { Text("Clear", color = Dsh.deleteText) }
                    },
                    dismiss = { TextButton(onClick = { dialog = null }) { Text("Cancel", color = Dsh.secondary) } }
                ) { Text("Saari saved chats phone se hat jayengi.") }
                Dlg.About -> {
                    val version = remember {
                        try { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" } catch (_: Throwable) { "" }
                    }
                    DshDialog(
                        title = "Deshboard AI",
                        onDismiss = { dialog = null },
                        confirm = { TextButton(onClick = { dialog = null }) { Text("OK", color = Dsh.orange) } }
                    ) { Text("Private, on-device AI dashboard. Chats aur models is phone mein rehte hain. Internet sirf web tools (search, page padhna, images, downloads) ke liye hai, aur tabhi jab tum Tavily key daalo. Tab tumhari search query Tavily ko jaati hai, aur site ke logos Google ki favicon service se aate hain. Key hataane par app poori tarah offline chalti hai.\n\nVersion $version") }
                }
                Dlg.TavilyKey -> {
                    var input by remember { mutableStateOf(tavilyKey) }
                    var show by remember { mutableStateOf(false) }
                    var result by remember { mutableStateOf("") }
                    var testing by remember { mutableStateOf(false) }
                    DshDialog(
                        title = "Tavily API key",
                        onDismiss = { dialog = null },
                        confirm = {
                            TextButton(onClick = {
                                tavilyKey = input.trim()
                                store.putTavilyKey(input)
                                dialog = null
                                toast(if (input.isBlank()) "Key hata di gayi" else "Key save ho gayi")
                            }) { Text("Save", color = Dsh.orange) }
                        },
                        dismiss = { TextButton(onClick = { dialog = null }) { Text("Cancel", color = Dsh.secondary) } }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("tavily.com par free key banao (mahine ke 1000 credits). Key sirf is phone me rehti hai aur sirf Tavily ko bheji jaati hai.", fontSize = 13.sp, lineHeight = 18.sp)
                            OutlinedTextField(
                                value = input,
                                onValueChange = { input = it.trim().take(120); result = "" },
                                singleLine = true,
                                placeholder = { Text("tvly-…", color = Dsh.hint) },
                                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Dsh.text, unfocusedTextColor = Dsh.text,
                                    cursorColor = Dsh.orange, focusedBorderColor = Dsh.orange, unfocusedBorderColor = Dsh.border
                                )
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    enabled = !testing && input.isNotBlank(),
                                    onClick = {
                                        testing = true
                                        result = ""
                                        val k = input
                                        scope.launch {
                                            result = try {
                                                "✅ " + withContext(Dispatchers.IO) { Tavily(k).usage() }
                                            } catch (e: ToolError) {
                                                "❌ " + (e.message ?: "Key check fail hua")
                                            } catch (e: Exception) {
                                                "❌ " + (e.message ?: e.javaClass.simpleName)
                                            }
                                            testing = false
                                        }
                                    }
                                ) { Text(if (testing) "Check ho raha hai…" else "Test key", color = Dsh.orange) }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { show = !show }) { Text(if (show) "Chhupao" else "Dikhao", color = Dsh.secondary) }
                            }
                            if (result.isNotEmpty()) Text(result, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                    }
                }
                Dlg.EditName -> {
                    var value by remember { mutableStateOf(userName) }
                    DshDialog(
                        title = "Aapka naam",
                        onDismiss = { dialog = null },
                        confirm = {
                            TextButton(onClick = {
                                val v = value.trim().ifEmpty { "User" }
                                userName = v
                                store.putStr("name", v)
                                dialog = null
                            }) { Text("Save", color = Dsh.orange) }
                        },
                        dismiss = { TextButton(onClick = { dialog = null }) { Text("Cancel", color = Dsh.secondary) } }
                    ) {
                        OutlinedTextField(
                            value = value,
                            onValueChange = { value = it.take(30) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Dsh.text, unfocusedTextColor = Dsh.text,
                                cursorColor = Dsh.orange, focusedBorderColor = Dsh.orange, unfocusedBorderColor = Dsh.border
                            )
                        )
                    }
                }
                Dlg.PickDefault -> DshDialog(
                    title = "Default module",
                    onDismiss = { dialog = null },
                    confirm = { TextButton(onClick = { dialog = null }) { Text("Close", color = Dsh.orange) } }
                ) {
                    Column {
                        modules.forEach { m ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    defaultModuleId = m.id
                                    store.putStr("defaultModule", m.id)
                                    dialog = null
                                }.padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = m.id == defaultModuleId,
                                    onClick = {
                                        defaultModuleId = m.id
                                        store.putStr("defaultModule", m.id)
                                        dialog = null
                                    },
                                    colors = RadioButtonDefaults.colors(selectedColor = Dsh.orange)
                                )
                                Text(m.name, color = Dsh.text)
                            }
                        }
                    }
                }
                Dlg.Prompts -> DshDialog(
                    title = "Quick prompts",
                    onDismiss = { dialog = null },
                    confirm = { TextButton(onClick = { dialog = null }) { Text("Close", color = Dsh.orange) } }
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        (savedPrompts.toList() + builtInPrompts).forEach { p ->
                            val isSaved = p in savedPrompts
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Dsh.altBg)
                                    .clickable {
                                        draft = p
                                        dialog = null
                                        newChat()
                                        draft = p
                                        go(Page.Chat)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(p, color = Dsh.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                if (isSaved) {
                                    IconButtonDsh(Icons.Filled.Close, "Remove prompt", {
                                        savedPrompts.remove(p)
                                        store.savePrompts(savedPrompts.toList())
                                    }, 32, Dsh.hint)
                                }
                            }
                        }
                    }
                }
                is Dlg.Info -> DshDialog(
                    title = d.title,
                    onDismiss = { dialog = null },
                    confirm = { TextButton(onClick = { dialog = null }) { Text("OK", color = Dsh.orange) } }
                ) { Text(d.body) }
            }

            if (plusOpen) PlusSheet(
                onDismiss = { plusOpen = false },
                onCamera = { plusOpen = false; startCamera(false) },
                onVideo = { plusOpen = false; startCamera(true) },
                onPhotos = { plusOpen = false; pickFiles.launch(arrayOf("image/*", "video/*")) },
                onFiles = { plusOpen = false; pickFiles.launch(arrayOf("*/*")) },
                webOn = webOn, onWeb = ::setWeb, mode = mode, onMode = ::setMode,
                onBrowser = { plusOpen = false; browserUrl = "https://www.google.com/" },
                onPlayStore = { plusOpen = false; browserUrl = "https://play.google.com/store/apps" },
                onDownloads = { plusOpen = false; downloadsOpen = true },
                running = downloads.size,
                onPrompts = { plusOpen = false; dialog = Dlg.Prompts }
            )
            if (downloadsOpen) DownloadsSheet(downloads, ::cancelDl, ::openDownloadsFolder) { downloadsOpen = false }
            viewer?.let { v -> AttViewer(v.first, v.second) { viewer = null } }
            browserUrl?.let { u ->
                Box(Modifier.fillMaxSize().background(Dsh.bg)) {
                    BrowserScreen(
                        start = u, downloads = downloads, onCancelDownload = ::cancelDl,
                        onDownload = { url, _ -> downloadUrl(url) }, onExternal = ::openUrl,
                        onAsk = { link -> browserUrl = null; askAboutPage(link) }, onClose = { browserUrl = null }
                    )
                }
            }

            val progress = importProgress
            if (progress != null) {
                AlertDialog(
                    onDismissRequest = {},
                    properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
                    containerColor = Dsh.card,
                    titleContentColor = Dsh.text,
                    textContentColor = Dsh.secondary,
                    title = { Text("Module import ho raha hai") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(importName, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            LinearProgressIndicator(progress = { progress }, color = Dsh.orange, trackColor = Dsh.divider, modifier = Modifier.fillMaxWidth())
                            Text("${(progress * 100).toInt()}%  ·  App band mat karo")
                        }
                    },
                    confirmButton = {},
                    dismissButton = { TextButton(onClick = { importJob?.cancel() }) { Text("Cancel", color = Dsh.deleteText) } }
                )
            }
        }
    }
}

@Composable
private fun DshDialog(
    title: String,
    onDismiss: () -> Unit,
    confirm: @Composable () -> Unit,
    dismiss: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Dsh.card,
        titleContentColor = Dsh.text,
        textContentColor = Dsh.secondary,
        title = { Text(title) },
        text = content,
        confirmButton = confirm,
        dismissButton = dismiss
    )
}

@Composable
private fun HomeScreen(
    onMenu: () -> Unit,
    onSearch: () -> Unit,
    onNewChat: () -> Unit,
    onModules: () -> Unit,
    onRecent: () -> Unit,
    onQuickPrompt: () -> Unit,
    onTab: (Page) -> Unit,
    moduleChip: String, defaultName: String, bottom: @Composable () -> Unit ) { Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.ime)) {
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
                    Text("On-device AI · Private", color = Dsh.hint, fontSize = 13.sp)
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
                        Modifier.clip(CircleShape).background(Dsh.mint).clickable(onClick = onModules).padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Memory, null, tint = Dsh.mintText, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(moduleChip, color = Dsh.mintText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(5.dp))
                        Icon(Icons.Filled.ChevronRight, null, tint = Dsh.mintText, modifier = Modifier.size(18.dp))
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
                FeatureCard(Modifier.weight(1f), Icons.Filled.Widgets, defaultName, "Local model ke saath kaam karo", onModules)
                FeatureCard(Modifier.weight(1f), Icons.Filled.Bolt, "Quick Prompt", "Tayyar prompts se jaldi shuru karo", onQuickPrompt)
                FeatureCard(Modifier.weight(1f), Icons.Filled.Description, "Recent Chats", "Apni pichli baatein dobara kholo", onRecent)
            }
            SurfaceCard(Modifier.fillMaxWidth().height(74.dp), radius = 16.dp) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(CircleShape).background(Dsh.mint), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Shield, null, tint = Dsh.mintText, modifier = Modifier.size(27.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("100% Private", color = Dsh.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("Chat aur files aapke phone par rehti hain. Web search on ho to sirf search ka sawal internet par jaata hai.", color = Dsh.hint, fontSize = 12.sp, maxLines = 2)
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
        bottom()
        if (WindowInsets.ime.getBottom(LocalDensity.current) == 0) BottomNav(Page.Home, onTab)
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
    moduleName: String,
    moduleState: String,
    moduleLoaded: Boolean,
    status: String,
    draft: String,
    onDraft: (String) -> Unit,
    messages: List<Msg>,
    generating: Boolean,
    atts: List<Att>, importing: Int, onRemoveAtt: (Att) -> Unit, onOpenAtt: (Int) -> Unit,
    webOn: Boolean, onWeb: (Boolean) -> Unit, mode: Mode, onMode: (Mode) -> Unit, onPlus: () -> Unit,
    downloads: List<Dl>, onCancelDl: (Dl) -> Unit,
    searchOpen: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    onSearch: () -> Unit,
    onMenu: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onRegenerate: () -> Unit,
    onContinue: () -> Unit,
    editing: Boolean,
    onEdit: (String) -> Unit,
    onCancelEdit: () -> Unit,
    onMic: () -> Unit,
    onNewChat: () -> Unit,
    onShare: () -> Unit,
    onSavePrompt: () -> Unit,
    onDeleteChat: () -> Unit,
    onToast: (String) -> Unit,
    webActions: WebActions
) {
    val listState = rememberLazyListState()
    val uiScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var menuFor by remember { mutableStateOf<String?>(null) }
    val showJump by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 300 } }
    val clipboard = LocalClipboardManager.current
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var sendTick by remember { mutableStateOf(0) }
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var menuOpen by remember { mutableStateOf(false) }
    val shown = if (searchOpen && query.isNotBlank()) messages.filter { it.text.contains(query, ignoreCase = true) } else messages
    val lastAssistantId = messages.lastOrNull { !it.fromUser }?.id

    // The list is reversed (newest = index 0, anchored to the bottom), so streaming text and the keyboard
    // never push the latest message out of view. A new/edited message always jumps back to the bottom.
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.scrollToItem(0) }
    // Edit starts: put the cursor in the box.
    LaunchedEffect(editing) {
        if (editing) {
            try { focus.requestFocus() } catch (_: Throwable) { }
            keyboard?.show()
        }
    }
    // After sending, keep the keyboard open and the cursor in the box.
    LaunchedEffect(sendTick) {
        if (sendTick > 0) {
            listState.scrollToItem(0)
            try { focus.requestFocus() } catch (_: Throwable) { }
            keyboard?.show()
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButtonDsh(Icons.Filled.Menu, "Open menu", onMenu, 40)
            Spacer(Modifier.width(10.dp))
            Text("Deshboard ", color = Dsh.text, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
            Text("AI", color = Dsh.orange, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            IconButtonDsh(if (searchOpen) Icons.Filled.Close else Icons.Filled.Search, "Search", onSearch, 40)
            Box {
                IconButtonDsh(Icons.Filled.MoreVert, "More options", { menuOpen = true }, 36)
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = Dsh.card) {
                    DropdownMenuItem(text = { Text("Naya chat", color = Dsh.text) }, onClick = { menuOpen = false; onNewChat() })
                    DropdownMenuItem(text = { Text("Chat share karo", color = Dsh.text) }, onClick = { menuOpen = false; onShare() })
                    DropdownMenuItem(text = { Text("Draft ko prompt save karo", color = Dsh.text) }, onClick = { menuOpen = false; onSavePrompt() })
                    DropdownMenuItem(text = { Text("Chat delete karo", color = Dsh.deleteText) }, onClick = { menuOpen = false; onDeleteChat() })
                }
            }
        }
        if (searchOpen) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(14.dp))
                    .background(Dsh.altBg).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Search, null, tint = Dsh.hint, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Is chat mein dhundho…", color = Dsh.hint, fontSize = 15.sp)
                    BasicTextField(
                        value = query,
                        onValueChange = onQuery,
                        singleLine = true,
                        textStyle = TextStyle(color = Dsh.text, fontSize = 15.sp),
                        cursorBrush = SolidColor(Dsh.orange),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        if (!imeOpen) Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo_sparkle), null, Modifier.size(48.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(moduleName, color = Dsh.text, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(if (moduleLoaded) Dsh.green else Dsh.hint))
                    Spacer(Modifier.width(7.dp))
                    Text(moduleState, color = Dsh.hint, fontSize = 15.sp)
                }
            }
            Box(Modifier.clip(CircleShape).background(Dsh.softOrange).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text("On-device", color = Dsh.accentText, fontSize = 12.sp)
            }
        }
        Divider(color = Dsh.divider, thickness = 1.dp, modifier = Modifier.padding(top = 8.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(painterResource(R.drawable.logo_sparkle), null, Modifier.size(64.dp))
                    Spacer(Modifier.height(14.dp))
                    Text("Naya chat shuru karo", color = Dsh.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Neeche message likho. Jawab isi phone par banta hai; web search on ho to zarurat par internet bhi use hota hai.",
                        color = Dsh.hint, fontSize = 14.sp, lineHeight = 19.sp, textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    if (shown.isEmpty()) {
                        item(key = "none") { Text("Koi message nahi mila.", color = Dsh.hint, modifier = Modifier.padding(top = 24.dp)) }
                    }
                    items(shown.asReversed(), key = { it.id }) { message ->
                        MessageItem(
                            message = message,
                            actions = webActions,
                            generating = generating,
                            isLastAssistant = message.id == lastAssistantId,
                            menuOpen = menuFor == message.id,
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuFor = message.id
                            },
                            onDismissMenu = { menuFor = null },
                            onCopy = {
                                clipboard.setText(AnnotatedString(message.text))
                                onToast("Copied")
                            },
                            onEdit = { onEdit(message.id) },
                            onRegenerate = onRegenerate,
                            onContinue = onContinue
                        )
                    }
                }
            }
            if (showJump) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(bottom = 10.dp, end = 14.dp)
                        .size(36.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Dsh.white.copy(alpha = 0.88f))
                        .border(1.dp, Dsh.border, CircleShape)
                        .clickable { uiScope.launch { listState.animateScrollToItem(0) } },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.KeyboardArrowDown, "Latest message", tint = Dsh.text, modifier = Modifier.size(24.dp))
                }
            }
        }
        Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))) {
            if (status.isNotEmpty()) {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = Dsh.orange, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(status, color = Dsh.hint, fontSize = 13.sp)
                }
            }
            if (editing) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(Dsh.softOrange)
                        .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Edit, null, tint = Dsh.accentText, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Message edit ho raha hai", color = Dsh.accentText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 240.dp))
                    IconButtonDsh(Icons.Filled.Close, "Cancel edit", onCancelEdit, 30, Dsh.accentText)
                }
            }
            DownloadBar(downloads, onCancelDl)
            Composer(
                draft = draft, onDraft = onDraft, atts = atts, importing = importing, onRemove = onRemoveAtt, onOpenAtt = onOpenAtt,
                webOn = webOn, onWeb = onWeb, mode = mode, onMode = onMode, generating = generating,
                onSend = { onSend(); sendTick++ }, onStop = onStop, onPlus = onPlus, onMic = onMic, focus = focus,
                placeholder = "Yahan message likho..."
            )
        }
    }
}

@Composable
private fun TextBubble(text: String, user: Boolean, modifier: Modifier = Modifier, pending: Boolean = false) {
    val animated by animateColorAsState(if (user) Dsh.userBubble else Dsh.white, animationSpec = tween(180), label = "bubble")
    Box(
        modifier.clip(RoundedCornerShape(20.dp))
            .background(animated)
            .then(if (user) Modifier else Modifier.border(1.dp, Dsh.divider, RoundedCornerShape(20.dp)))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        if (pending) {
            val transition = rememberInfiniteTransition(label = "typing")
            val alpha by transition.animateFloat(
                initialValue = 0.35f, targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "typing-alpha"
            )
            Text("Soch raha hai…", color = Dsh.hint.copy(alpha = alpha), fontSize = (17 * Dsh.fontScale).sp, lineHeight = (24 * Dsh.fontScale).sp)
        } else if (user) {
            Text(text, color = Dsh.text, fontSize = (17 * Dsh.fontScale).sp, lineHeight = (24 * Dsh.fontScale).sp)
        } else {
            MarkdownText(text)
        }
    }
}

@Composable
private fun HistoryScreen(
    chats: List<Chat>,
    query: String,
    onQuery: (String) -> Unit,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val list = if (query.isBlank()) chats else chats.filter { c ->
        c.title.contains(query, ignoreCase = true) || c.msgs.any { it.text.contains(query, ignoreCase = true) }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButtonDsh(Icons.Filled.ArrowBack, "Back", onBack, 42)
            Text("Recent Chats", color = Dsh.text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f).padding(start = 12.dp))
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp).clip(RoundedCornerShape(14.dp))
                .background(Dsh.altBg).padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Search, null, tint = Dsh.hint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Chats mein dhundho…", color = Dsh.hint, fontSize = 15.sp)
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    singleLine = true,
                    textStyle = TextStyle(color = Dsh.text, fontSize = 15.sp),
                    cursorBrush = SolidColor(Dsh.orange),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (list.isEmpty()) {
                Text(
                    if (chats.isEmpty()) "Abhi koi chat nahi hai. Home se Naya Chat shuru karo." else "Koi chat nahi mili.",
                    color = Dsh.hint,
                    modifier = Modifier.padding(top = 24.dp)
                )
            }
            list.forEach { c ->
                SurfaceCard(Modifier.fillMaxWidth().clickable { onOpen(c.id) }, radius = 16.dp) {
                    Row(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.ChatBubbleOutline, null, tint = Dsh.orange, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.title, color = Dsh.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(c.msgs.lastOrNull()?.text ?: "", color = Dsh.hint, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(fmtDate(c.updated), color = Dsh.hint, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        IconButtonDsh(Icons.Filled.Delete, "Delete chat", { onDelete(c.id) }, 40, Dsh.hint)
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun ModulesScreen(
    modules: List<ModuleInfo>,
    loadedId: String?,
    loadingId: String?,
    filter: ModuleFilter,
    onFilter: (ModuleFilter) -> Unit,
    onImport: () -> Unit,
    onSelect: (String) -> Unit,
    onLoad: (ModuleInfo) -> Unit,
    onUnload: () -> Unit,
    onDelete: (String) -> Unit,
    onTab: (Page) -> Unit
) {
    val filtered = when (filter) {
        ModuleFilter.All -> modules
        ModuleFilter.Loaded -> modules.filter { it.id == loadedId }
        ModuleFilter.NotLoaded -> modules.filter { it.id != loadedId }
    }
    var menuOpen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo_robot), null, Modifier.size(44.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Deshboard AI", color = Dsh.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Apna AI. Apne device pe.", color = Dsh.hint, fontSize = 13.sp)
            }
            Box {
                IconButtonDsh(Icons.Filled.MoreVert, "More options", { menuOpen = true }, 38)
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = Dsh.card) {
                    DropdownMenuItem(text = { Text("Import Module", color = Dsh.text) }, onClick = { menuOpen = false; onImport() })
                    if (loadedId != null) {
                        DropdownMenuItem(text = { Text("Loaded module unload karo", color = Dsh.text) }, onClick = { menuOpen = false; onUnload() })
                    }
                }
            }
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
                ModuleCard(
                    module = module,
                    loaded = module.id == loadedId,
                    loading = module.id == loadingId,
                    onSelect = { onSelect(module.id) },
                    onLoad = { onLoad(module) },
                    onUnload = onUnload,
                    onDelete = { onDelete(module.id) }
                )
            }
            if (modules.isEmpty()) {
                SurfaceCard(Modifier.fillMaxWidth(), radius = 16.dp) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Abhi koi module nahi hai", color = Dsh.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Import Module dabao aur phone se ek .litertlm model chuno (jaise Gemma 3 1B). Model HuggingFace ke litert-community se download hota hai. Import ke baad Load dabao aur chat shuru karo.",
                            color = Dsh.hint, fontSize = 14.sp, lineHeight = 19.sp
                        )
                    }
                }
            } else if (filtered.isEmpty()) {
                Text("Is filter mein koi module nahi hai.", color = Dsh.hint, modifier = Modifier.padding(20.dp))
            }
            Spacer(Modifier.height(5.dp))
        }
        BottomNav(Page.Modules, onTab)
    }
}

@Composable
private fun ModuleCard(
    module: ModuleInfo,
    loaded: Boolean,
    loading: Boolean,
    onSelect: () -> Unit,
    onLoad: () -> Unit,
    onUnload: () -> Unit,
    onDelete: () -> Unit
) {
    SurfaceCard(Modifier.fillMaxWidth(), radius = 16.dp) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(moduleIcon(module.name)), module.name, Modifier.size(56.dp).clip(RoundedCornerShape(15.dp)).clickable(onClick = onSelect))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f).clickable(onClick = onSelect)) {
                    Text(module.name, color = Dsh.text, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val label = when {
                        loading -> "Loading…"
                        loaded -> "Ready"
                        else -> "Not loaded"
                    }
                    Text("$label  ·  ${fmtSize(module.bytes)}", color = Dsh.hint, fontSize = 14.sp)
                    if (loaded) {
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
            Divider(color = Dsh.divider, modifier = Modifier.padding(vertical = 10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (loaded) {
                    ActionButton("Unload", Modifier.weight(1f), false, Icons.Filled.PowerSettingsNew, onUnload)
                } else if (loading) {
                    ActionButton("Loading…", Modifier.weight(1f), false, Icons.Filled.Download, {}, filled = false)
                } else {
                    ActionButton("Load", Modifier.weight(1f), false, Icons.Filled.Download, onLoad, filled = true)
                }
                ActionButton("Delete", Modifier.weight(1f), true, Icons.Filled.Delete, onDelete)
            }
        }
    }
}

@Composable
private fun ModuleDetailScreen(
    module: ModuleInfo,
    loaded: Boolean,
    loading: Boolean,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().height(62.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButtonDsh(Icons.Filled.ArrowBack, "Back", onBack, 42)
            Text(module.name, color = Dsh.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 12.dp))
            Box {
                IconButtonDsh(Icons.Filled.MoreVert, "More options", { menuOpen = true }, 38)
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = Dsh.card) {
                    DropdownMenuItem(text = { Text("Delete module", color = Dsh.deleteText) }, onClick = { menuOpen = false; onDelete() })
                }
            }
        }
        SurfaceCard(Modifier.fillMaxWidth(), radius = 20.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 22.dp)) {
                val big = if ("gemma" in module.name.lowercase()) R.drawable.mod_gemma_big else moduleIcon(module.name)
                Image(painterResource(big), module.name, Modifier.size(110.dp).align(Alignment.CenterHorizontally).clip(RoundedCornerShape(24.dp)))
                Spacer(Modifier.height(12.dp))
                Text(module.name, color = Dsh.text, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(12.dp))
                Box(Modifier.clip(CircleShape).background(Dsh.softOrange).align(Alignment.CenterHorizontally).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(if (loading) "Loading…" else if (loaded) "Loaded" else "Not loaded", color = Dsh.accentText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Divider(color = Dsh.divider, modifier = Modifier.padding(vertical = 14.dp))
                DetailRow(Icons.Filled.Storage, "Size", fmtSize(module.bytes))
                DetailRow(Icons.Filled.Description, "Type", ".litertlm")
                DetailRow(Icons.Outlined.FolderOpen, "Location", "App storage")
                DetailRow(Icons.Outlined.AccessTime, "Last used", if (module.lastUsed > 0) fmtDate(module.lastUsed) else "Kabhi nahi")
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Module actions", color = Dsh.text, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp))
        ActionButton(
            if (loading) "Loading…" else if (loaded) "Unload module" else "Load module",
            Modifier.fillMaxWidth(), false, Icons.Filled.PowerSettingsNew,
            { if (!loading) onToggle() }, filled = true
        )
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
        Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Dsh.hint, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 3.dp))
}

@Composable
private fun SettingsScreen(
    userName: String,
    onName: () -> Unit,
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
    onAbout: () -> Unit,
    webOn: Boolean,
    onWebOn: (Boolean) -> Unit,
    keyHint: String,
    onKey: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo_robot), null, Modifier.size(44.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Deshboard AI", color = Dsh.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Apna AI. Apne device pe.", color = Dsh.hint, fontSize = 13.sp)
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Settings", color = Dsh.text, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 12.dp))
            SurfaceCard(Modifier.fillMaxWidth().height(82.dp).clickable(onClick = onName), radius = 16.dp) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(54.dp).clip(CircleShape).background(Dsh.softOrange), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Person, null, tint = Dsh.orange, modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text(userName, color = Dsh.text, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Local AI mode", color = Dsh.hint, fontSize = 15.sp)
                    }
                    Icon(Icons.Filled.Edit, null, tint = Dsh.hint, modifier = Modifier.size(22.dp))
                }
            }
            SectionLabel("Chat")
            SettingsGroup {
                SettingRow(Icons.Filled.Widgets, "Default module", defaultModule, onDefaultModule)
                SettingToggle(Icons.Outlined.ChatBubbleOutline, "Hinglish replies", hinglish, onHinglish)
                SettingToggle(Icons.Filled.Bolt, "Streaming animation", streaming, onStreaming)
                SettingRow(Icons.Outlined.TextFields, "Message font size", fontSizeName, onFontSize)
            }
            SectionLabel("Web (internet tools)")
            SettingsGroup {
                SettingToggle(Icons.Outlined.Language, "Web search & read", webOn, onWebOn)
                SettingRow(Icons.Filled.Key, "Tavily API key", keyHint, onKey)
            }
            SectionLabel("Storage")
            SettingsGroup {
                SettingRow(Icons.Filled.Download, "Imported modules", "", onImported)
                SettingRow(Icons.Filled.Delete, "Clear chat history", "", onClearHistory)
            }
            SectionLabel("App")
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
private fun DrawerSheet(
    userName: String,
    recents: List<Chat>,
    onOpenChat: (String) -> Unit,
    onSelect: (String) -> Unit
) {
    Column(
        Modifier.fillMaxHeight().fillMaxWidth(0.62f).widthIn(max = 320.dp)
            .background(Dsh.bg).navigationBarsPadding().padding(horizontal = 16.dp).verticalScroll(rememberScrollState())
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
                Text(userName.take(1).uppercase(), color = Dsh.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(userName, color = Dsh.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Dsh.green))
                    Spacer(Modifier.width(6.dp))
                    Text("Local mode", color = Dsh.hint, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(15.dp))
        DrawerItem(Icons.Outlined.ChatBubbleOutline, "Naya Chat", selected = true) { onSelect("chat") }
        DrawerItem(Icons.Filled.History, "Recent Chats") { onSelect("recent chats") }
        DrawerItem(Icons.Outlined.BookmarkBorder, "Saved Prompts") { onSelect("saved prompts") }
        DrawerItem(Icons.Filled.Widgets, "Modules") { onSelect("modules") }
        DrawerItem(Icons.Filled.Settings, "Settings") { onSelect("settings") }
        Divider(color = Dsh.divider, modifier = Modifier.padding(vertical = 13.dp))
        Text("Recent", color = Dsh.hint, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        if (recents.isEmpty()) {
            Text("Abhi koi chat nahi", color = Dsh.hint, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        }
        recents.forEach { c -> RecentDrawerItem(c.title) { onOpenChat(c.id) } }
        Spacer(Modifier.weight(1f, fill = false))
        Divider(color = Dsh.divider, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
        DrawerItem(Icons.Filled.HelpOutline, "Help & About") { onSelect("help & about") }
        Spacer(Modifier.height(12.dp))
    }
}

/** Quiet icon-only action under an answer (like ChatGPT / Claude): no border, no label. */
@Composable
private fun IconAction(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = Dsh.hint, modifier = Modifier.size(17.dp))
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
private fun DetailRow(icon: ImageVector, label: String, value: String) {
    Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Dsh.hint, modifier = Modifier.size(22.dp))
        Text(label, color = Dsh.hint, fontSize = 15.sp, modifier = Modifier.padding(start = 18.dp).weight(1f))
        Text(value, color = Dsh.text, fontSize = 15.sp)
    }
    Divider(color = Dsh.divider)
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
        Modifier.fillMaxWidth().padding(bottom = 7.dp).clip(RoundedCornerShape(11.dp)).background(Dsh.altBg)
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
        else -> Dsh.altBg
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


// ---------------------------------------------------------------------------------------------
// Chat message row (long-press menu) + lightweight Markdown renderer for AI replies
// ---------------------------------------------------------------------------------------------

@Composable
private fun MessageItem(
    message: Msg,
    actions: WebActions,
    generating: Boolean,
    isLastAssistant: Boolean,
    menuOpen: Boolean,
    onLongPress: () -> Unit,
    onDismissMenu: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onRegenerate: () -> Unit,
    onContinue: () -> Unit
) {
    CompositionLocalProvider(LocalWebActions provides actions) {
        MessageItemBody(message, generating, isLastAssistant, menuOpen, onLongPress, onDismissMenu, onCopy, onEdit, onRegenerate, onContinue)
    }
}

@Composable
private fun MessageItemBody(
    message: Msg,
    generating: Boolean,
    isLastAssistant: Boolean,
    menuOpen: Boolean,
    onLongPress: () -> Unit,
    onDismissMenu: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onRegenerate: () -> Unit,
    onContinue: () -> Unit
) {
    val longPress by rememberUpdatedState(onLongPress)
    val hold = Modifier.pointerInput(message.id) { detectTapGestures(onLongPress = { longPress() }) }
    if (message.fromUser) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f, fill = false)) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val sentAtts = remember(message.extra) { Atts.parse(message.extra) }
                            val webActs = LocalWebActions.current
                            if (sentAtts.isNotEmpty()) SentAttachments(sentAtts) { i -> webActs.openAtt(sentAtts, i) }
                            TextBubble(message.text, true, Modifier.widthIn(max = 300.dp).then(hold))
                        }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = onDismissMenu, containerColor = Dsh.card) {
                        DropdownMenuItem(
                            text = { Text("Copy", color = Dsh.text) },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, tint = Dsh.text, modifier = Modifier.size(20.dp)) },
                            onClick = { onDismissMenu(); onCopy() }
                        )
                        DropdownMenuItem(
                            text = { Text("Edit karke dobara bhejo", color = Dsh.text) },
                            leadingIcon = { Icon(Icons.Filled.Edit, null, tint = Dsh.text, modifier = Modifier.size(20.dp)) },
                            onClick = { onDismissMenu(); onEdit() }
                        )
                    }
                }
                Box(Modifier.size(40.dp).clip(CircleShape).background(Dsh.softOrange), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Person, null, tint = Dsh.orange, modifier = Modifier.size(25.dp))
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(fmtTime(message.time), color = Dsh.hint, fontSize = 11.sp, modifier = Modifier.padding(end = 48.dp))
        }
    } else {
        val ev = remember(message.extra) { Evidence.parse(message.extra) }
        val running = generating && isLastAssistant
        val pending = message.text.isEmpty() && running
        val canContinue = isLastAssistant && !generating && !message.text.startsWith("⚠️")
        val panelRunning = running && (message.text.isEmpty() || ev.steps.any { !it.done })
        Column(Modifier.fillMaxWidth()) {
            ActivityPanel(message.id, ev, panelRunning)
            Box(Modifier.fillMaxWidth()) {
                AssistantText(message.text, pending && ev.steps.isEmpty(), if (pending) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().then(hold))
                DropdownMenu(expanded = menuOpen && !pending, onDismissRequest = onDismissMenu, containerColor = Dsh.card) {
                    DropdownMenuItem(
                        text = { Text("Copy", color = Dsh.text) },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, tint = Dsh.text, modifier = Modifier.size(20.dp)) },
                        onClick = { onDismissMenu(); onCopy() }
                    )
                    if (isLastAssistant && !generating) {
                        DropdownMenuItem(
                            text = { Text("Dubara banao", color = Dsh.text) },
                            leadingIcon = { Icon(Icons.Filled.Refresh, null, tint = Dsh.text, modifier = Modifier.size(20.dp)) },
                            onClick = { onDismissMenu(); onRegenerate() }
                        )
                    }
                    if (canContinue) {
                        DropdownMenuItem(
                            text = { Text("Aage likho (Continue)", color = Dsh.text) },
                            leadingIcon = { Icon(Icons.Filled.PlayArrow, null, tint = Dsh.text, modifier = Modifier.size(20.dp)) },
                            onClick = { onDismissMenu(); onContinue() }
                        )
                    }
                }
            }
            ImageGallery(ev.images)
            DownloadCards(message.id, ev.downloads)
            if (!running) SourcesPill(ev.sources)
            if (!pending && message.text.isNotEmpty()) {
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconAction(Icons.Outlined.ContentCopy, "Copy") { onCopy() }
                    if (isLastAssistant && !generating) {
                        IconAction(Icons.Filled.Refresh, "Dubara banao") { onRegenerate() }
                        if (canContinue) IconAction(Icons.Filled.PlayArrow, "Aage likho") { onContinue() }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(fmtTime(message.time), color = Dsh.hint, fontSize = 11.sp)
                }
            }
        }
    }
}

/** Assistant text sits directly on the page (no bubble), like the Claude app. */
@Composable
private fun AssistantText(text: String, pending: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.padding(vertical = 2.dp)) {
        if (pending) {
            val transition = rememberInfiniteTransition(label = "typing")
            val alpha by transition.animateFloat(
                initialValue = 0.35f, targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "typing-alpha"
            )
            Text("Soch raha hai…", color = Dsh.hint.copy(alpha = alpha), fontSize = (17 * Dsh.fontScale).sp, lineHeight = (24 * Dsh.fontScale).sp)
        } else if (text.isNotEmpty()) {
            MarkdownText(text)
        }
    }
}

private sealed class MdBlock {
    data class Para(val text: String) : MdBlock()
    data class Head(val level: Int, val text: String) : MdBlock()
    data class Item(val indent: Int, val marker: String, val text: String) : MdBlock()
    data class Code(val lang: String, val code: String) : MdBlock()
}

private val mdItemRe = Regex("^(\\s*)([-*+•]|\\d{1,3}[.)])\\s+(.*)$")
private val mdHeadRe = Regex("^\\s{0,3}(#{1,4})\\s+(.*)$")
private val mdRuleRe = Regex("^\\s*([-*_])(\\s*\\1){2,}\\s*$")

private fun parseMd(src: String): List<MdBlock> {
    val out = ArrayList<MdBlock>()
    val para = StringBuilder()
    fun flushPara() {
        if (para.isNotBlank()) out.add(MdBlock.Para(para.toString().trimEnd()))
        para.clear()
    }
    val lines = src.replace("\r", "").split("\n")
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val t = line.trim()
        if (t.startsWith("```")) {
            flushPara()
            val lang = t.removePrefix("```").trim()
            val code = StringBuilder()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                if (code.isNotEmpty()) code.append('\n')
                code.append(lines[i])
                i++
            }
            out.add(MdBlock.Code(lang, code.toString()))
            i++
            continue
        }
        val h = mdHeadRe.matchEntire(line)
        val li = mdItemRe.matchEntire(line)
        when {
            t.isEmpty() -> flushPara()
            mdRuleRe.matches(line) -> flushPara()
            h != null -> {
                flushPara()
                out.add(MdBlock.Head(h.groupValues[1].length, h.groupValues[2].trim()))
            }
            li != null -> {
                flushPara()
                val m = li.groupValues[2]
                out.add(MdBlock.Item(li.groupValues[1].length / 2, if (m[0].isDigit()) m else "•", li.groupValues[3]))
            }
            else -> {
                if (para.isNotEmpty()) para.append('\n')
                para.append(line)
            }
        }
        i++
    }
    flushPara()
    return out
}

/** Inline markdown: **bold**, *italic* / _italic_, `code`. Unmatched markers are shown as plain text. */
private val MD_LINK = Regex("""\[([^\]\n]{1,90})\]\((https?://(?:[^\s()]|\([^\s()]*\))+)\)""")
private val BARE_URL = Regex("""https?://(?:[^\s()<>\[\]"*`]|\([^\s()]*\))+""")

private fun AnnotatedString.Builder.link(url: String, label: String) =
    withLink(LinkAnnotation.Url(url, TextLinkStyles(SpanStyle(color = Dsh.accentText, textDecoration = TextDecoration.Underline)))) { append(label) }

private fun linkName(u: String): String {
    val x = android.net.Uri.parse(u)
    val host = x.host?.removePrefix("www.") ?: u
    val last = x.lastPathSegment?.take(40)
    return if (last.isNullOrBlank()) host else "$host · $last"
}

private fun AnnotatedString.Builder.md(s: String, codeBg: Color) {
    var i = 0
    val plain = StringBuilder()
    fun flush() {
        if (plain.isNotEmpty()) {
            append(plain.toString())
            plain.clear()
        }
    }
    while (i < s.length) {
        val c = s[i]
        if (c == '`') {
            val e = s.indexOf('`', i + 1)
            if (e > i + 1) {
                flush()
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) { append(s.substring(i + 1, e)) }
                i = e + 1
                continue
            }
        }
        if (s.startsWith("**", i)) {
            val e = s.indexOf("**", i + 2)
            if (e > i + 2) {
                flush()
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { md(s.substring(i + 2, e), codeBg) }
                i = e + 2
                continue
            }
        }
        if ((c == '*' || c == '_') && i + 1 < s.length && !s[i + 1].isWhitespace() && s[i + 1] != c) {
            val e = s.indexOf(c, i + 1)
            val boundaryOk = c == '*' || i == 0 || !s[i - 1].isLetterOrDigit()
            if (e > i + 1 && !s[e - 1].isWhitespace() && boundaryOk) {
                flush()
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { md(s.substring(i + 1, e), codeBg) }
                i = e + 1
                continue
            }
        }
        val named = if (c == '[') MD_LINK.matchAt(s, i) else null
        if (named != null) {
            flush()
            link(named.groupValues[2], named.groupValues[1])
            i = named.range.last + 1
            continue
        }
        val bare = if (c == 'h') BARE_URL.matchAt(s, i) else null
        if (bare != null) {
            flush()
            val u = bare.value.trimEnd('.', ',', ';', ':', '!', '?')
            link(u, linkName(u))
            i += u.length
            continue
        }
        if (c == '[') {
            val e = s.indexOf(']', i + 1)
            if (e in (i + 2)..(i + 3) && s.substring(i + 1, e).all { it.isDigit() }) {
                flush()
                withStyle(SpanStyle(color = Dsh.accentText, fontWeight = FontWeight.Bold, fontSize = 12.sp, baselineShift = BaselineShift.Superscript)) {
                    append(s.substring(i, e + 1))
                }
                i = e + 1
                continue
            }
        }
        plain.append(c)
        i++
    }
    flush()
}

@Composable
private fun MarkdownText(text: String) {
    val blocks = remember(text) { parseMd(text) }
    val clipboard = LocalClipboardManager.current
    val size = 17 * Dsh.fontScale
    val codeBg = Dsh.altBg
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { b ->
            when (b) {
                is MdBlock.Para -> Text(
                    buildAnnotatedString { md(b.text, codeBg) },
                    color = Dsh.text, fontSize = size.sp, lineHeight = (size * 1.41f).sp
                )
                is MdBlock.Head -> Text(
                    buildAnnotatedString { md(b.text, codeBg) },
                    color = Dsh.text, fontWeight = FontWeight.Bold,
                    fontSize = (size + if (b.level == 1) 4f else if (b.level == 2) 2f else 1f).sp,
                    lineHeight = (size * 1.45f).sp
                )
                is MdBlock.Item -> Row(Modifier.padding(start = (b.indent * 14).dp)) {
                    Text(b.marker, color = Dsh.accentText, fontSize = size.sp, lineHeight = (size * 1.41f).sp, modifier = Modifier.widthIn(min = 18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        buildAnnotatedString { md(b.text, codeBg) },
                        color = Dsh.text, fontSize = size.sp, lineHeight = (size * 1.41f).sp, modifier = Modifier.weight(1f)
                    )
                }
                is MdBlock.Code -> {
                var copied by remember { mutableStateOf(false) }
                LaunchedEffect(copied) { if (copied) { delay(1500); copied = false } }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(codeBg)
                        .border(1.dp, Dsh.divider, RoundedCornerShape(10.dp))
                ) {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(b.lang.ifBlank { "code" }, color = Dsh.hint, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { clipboard.setText(AnnotatedString(b.code)); copied = true }) {
                            Text(if (copied) "Copied ✓" else "Copy code", color = Dsh.accentText, fontSize = 12.sp)
                        }
                    }
                    Text(
                        b.code, color = Dsh.text, fontFamily = FontFamily.Monospace, fontSize = (13 * Dsh.fontScale).sp,
                        lineHeight = (19 * Dsh.fontScale).sp,
                        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                    )
                }
                }
            }
        }
    }
}
