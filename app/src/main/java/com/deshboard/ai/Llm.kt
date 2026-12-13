package com.deshboard.ai

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.google.ai.edge.litertlm.ToolProvider
import com.deshboard.ai.web.Actions
import com.deshboard.ai.web.Budget
import com.deshboard.ai.web.Mode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Real on-device inference through Google's LiteRT-LM runtime (.litertlm models, CPU backend); optional web tools run automatically inside a reply.
 * Only one module is loaded at a time to keep RAM use under control.
 */
object Llm {
    var loadedId by mutableStateOf<String?>(null)
        private set
    var loadingId by mutableStateOf<String?>(null)
        private set

    /** Set from the dashboard (Low / Medium / Max); every reply uses it. */
    @Volatile var currentMode: Mode = Mode.MEDIUM

    private var engine: Engine? = null
    /** The loaded engine can take pictures. Vision is loaded only when a picture is first sent (saves RAM). */
    var visionOn = false
        private set
    /** Modules whose file has no picture encoder (or it would not start). */
    private val noVision = HashSet<String>()

    /** True when a (re)load is needed before [id] can be used for this message. */
    fun needsLoad(id: String, pictures: Boolean): Boolean = loadedId != id || (pictures && !visionOn && id !in noVision)

    /** Measured on a 2 fast + 6 slow core phone (Gemma 4 E2B): 4 threads read the prompt faster than the default, reply speed about the same. */
    private val cpuThreads = minOf(4, Runtime.getRuntime().availableProcessors())

    /** Only one of load / unload / generate touches the native engine at a time (prevents crash on unload while replying). */
    private val gate = Mutex()

    /** "-gpu" .litertlm files carry only a GPU text decoder (no tf_lite_prefill_decode) and cannot run on the CPU backend. */
    private fun gpuOnly(file: File): Boolean = try {
        val buf = ByteArray(131072)
        val n = file.inputStream().use { it.read(buf) }
        val head = String(buf, 0, maxOf(n, 0), Charsets.ISO_8859_1)
        "tf_lite_artisan_text_decoder" in head && "tf_lite_prefill_decode" !in head
    } catch (_: Throwable) {
        false
    }

    /** Tokens the loaded engine really accepts: the size it was started with, or 4096 when that start failed. */
    @Volatile var ctxTokens: Int = 4096
    /** Set when the last prompt had to be cut to fit the window; the app tells the user. */
    @Volatile var lastCut: String? = null

    suspend fun load(ctx: Context, module: ModuleInfo, file: File, vision: Boolean = false) {
        if (!file.exists()) throw IllegalStateException("Model file nahi mili: ${file.name}")
        val gpu = withContext(Dispatchers.IO) { gpuOnly(file) }
        loadingId = module.id
        try {
            gate.withLock {
              withContext(Dispatchers.Default) {
                closeEngine()
                fun backend() = if (gpu) Backend.GPU() else Backend.CPU(threadCount = cpuThreads)
                fun start(tokens: Int?, pictures: Boolean) = Engine(
                    EngineConfig(
                        modelPath = file.absolutePath,
                        backend = backend(),
                        visionBackend = if (pictures) backend() else null,
                        maxNumTokens = tokens,
                        maxNumImages = if (pictures) 5 else null,
                        cacheDir = ctx.cacheDir.absolutePath
                    )
                ).also { it.initialize() }
                // E4B is a much bigger file, so it gets a smaller window increase than E2B (RAM).
                val want = if (file.length() > 3_000_000_000L) 5120 else 6144
                val seeing = if (vision && module.id !in noVision) try { start(want, true) } catch (t: Exception) { null } else null
                if (vision && seeing == null) noVision.add(module.id)
                var sized = true
                engine = seeing ?: try { start(want, false) } catch (t: Exception) { sized = false; start(null, false) }
                ctxTokens = if (seeing != null || sized) want else 4096
                visionOn = seeing != null
              }
            }
            loadedId = module.id
        } catch (t: Throwable) {
            loadedId = null
            if (gpu && t !is CancellationException) {
                throw IllegalStateException(
                    "GPU model hai (-gpu). " + (t.message ?: t.javaClass.simpleName) +
                        "\n\nAgar GPU par nahi chala to CPU wala model import karo: gemma-4-E2B-it.litertlm (bina -gpu).", t
                )
            }
            throw t
        } finally {
            loadingId = null
        }
    }

    suspend fun unload() {
        // Closing a multi-GB model takes time: never on the UI thread.
        gate.withLock { withContext(Dispatchers.Default) { closeEngine() } }
    }

    private fun closeEngine() {
        try {
            engine?.close()
        } catch (_: Throwable) {
        }
        engine = null
        loadedId = null
        visionOn = false
    }

    private fun clean(history: List<Pair<Boolean, String>>, mode: Mode, maxChars: Int = mode.historyChars): List<Pair<Boolean, String>> {
        if (maxChars <= 0) return emptyList()
        val out = ArrayList<Pair<Boolean, String>>()
        for (p in history.takeLast(mode.historyTurns)) {
            if (p.second.isBlank() || p.second.startsWith("⚠️")) continue
            if (out.isEmpty()) {
                if (!p.first) continue
            } else if (out.last().first == p.first) {
                out.removeAt(out.size - 1)
            }
            out.add(p)
        }
        if (out.isNotEmpty() && out.last().first) out.removeAt(out.size - 1)
        // Small context window: keep only the newest turns, long ones cut short.
        var used = 0
        return out.asReversed().map { it.first to it.second.take(mode.perTurnChars) }
            .takeWhile { used += it.second.length; used <= minOf(mode.historyChars, maxChars) }.asReversed().dropWhile { !it.first }
    }

    /** Streams reply pieces to [onToken] on the main thread. Cancel the calling coroutine to stop. */
    suspend fun generate(
        history: List<Pair<Boolean, String>>,
        prompt: String,
        system: String,
        tools: List<ToolProvider> = emptyList(),
        images: List<String> = emptyList(),
        mode: Mode = currentMode,
        onToken: (String) -> Unit
    ) {
        gate.withLock {
        val e = engine ?: throw IllegalStateException("Module load nahi hai")
        withContext(Dispatchers.Default) {
            var emitted = false
            // Round 15: count the window before sending. What does not fit is cut here, never sent ("11527 >= 4096").
            lastCut = null
            val sysTok = Budget.tokens((system + mode.prompt).length)
            val seeing = images.isNotEmpty() && visionOn
            var pics = if (seeing) images else emptyList()
            var text = prompt
            val avail = ctxTokens - Budget.OUT_RESERVE - Budget.OVERHEAD - sysTok - (if (tools.isNotEmpty()) 350 else 0)
            if (Budget.tokens(text.length) + pics.size * Budget.IMAGE_TOKENS > avail) {
                // Pictures give way first (keep one), then the text.
                while (pics.size > 1 && Budget.tokens(text.length) + pics.size * Budget.IMAGE_TOKENS > avail) pics = pics.dropLast(1)
                val textRoom = avail - pics.size * Budget.IMAGE_TOKENS
                if (Budget.tokens(text.length) > textRoom) {
                    text = Budget.trimPrompt(text, (textRoom * Budget.CHARS_PER_TOKEN).toInt().coerceAtLeast(400))
                }
                lastCut = "Ye sandesh / files model ki memory (${ctxTokens} token) se bade the, isliye kuch hissa kaat kar padha gaya."
            }
            val histRoom = avail - Budget.tokens(text.length) - pics.size * Budget.IMAGE_TOKENS
            val histChars = if (histRoom < 150) 0 else (histRoom * Budget.CHARS_PER_TOKEN).toInt()
            suspend fun attempt(past: List<Pair<Boolean, String>>, think: Boolean, say: String = text, shown: List<String> = pics) {
                val initial = past.map { (user, text) ->
                    if (user) Message.user(text) else Message.model(text)
                }
                val config = ConversationConfig(
                    systemInstruction = Contents.of(system + mode.prompt),
                    initialMessages = initial,
                    tools = tools,
                    // Tool calls need exact URLs/queries, so be less "creative" when tools are on.
                    samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = if (tools.isEmpty()) 0.8 else 0.3),
                    maxOutputToken = mode.maxOutput,
                    thinkingConfig = if (think) ThinkingConfig(true, 384) else null
                )
                e.createConversation(config).use { conversation ->
                    try {
                        val reply = if (shown.isNotEmpty() && visionOn) {
                            conversation.sendMessageAsync(Contents.of(shown.map { Content.ImageFile(it) } + Content.Text(say)))
                        } else conversation.sendMessageAsync(say)
                        reply.collect { message ->
                            val piece = message.toString()
                            // Thinking arrives on its own channel, so these pieces are empty.
                            if (piece.isEmpty()) return@collect
                            emitted = true
                            withContext(Dispatchers.Main.immediate) { onToken(piece) }
                        }
                    } catch (c: CancellationException) {
                        try { conversation.cancelProcess() } catch (_: Throwable) { }
                        throw c
                    }
                }
            }
            try {
                attempt(clean(history, mode, histChars), mode.thinking)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Exception) {
                if (emitted) throw t
                // The window was full before the answer began: try once more without the old turns, then with half the text and
                // no pictures, instead of showing an error. Some models have no thinking mode: answer them without it.
                if (Actions.isOverflow(t.message)) {
                    try {
                        attempt(emptyList(), false)
                    } catch (c: CancellationException) {
                        throw c
                    } catch (t2: Exception) {
                        if (emitted || !Actions.isOverflow(t2.message)) throw t2
                        lastCut = "Ye sandesh / files model ki memory se bade the, isliye sirf aadha hissa padha gaya."
                        attempt(emptyList(), false, Budget.trimPrompt(text, maxOf(400, text.length / 2)), emptyList())
                    }
                }
                else if (mode.thinking) attempt(clean(history, mode, histChars), false)
                else throw t
            }
        }
        }
    }
}
