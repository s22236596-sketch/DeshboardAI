package com.deshboard.ai

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ToolProvider
import com.deshboard.ai.web.Actions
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

    private var engine: Engine? = null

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

    suspend fun load(ctx: Context, module: ModuleInfo, file: File) {
        if (!file.exists()) throw IllegalStateException("Model file nahi mili: ${file.name}")
        val gpu = withContext(Dispatchers.IO) { gpuOnly(file) }
        loadingId = module.id
        try {
            gate.withLock {
              withContext(Dispatchers.Default) {
                closeEngine()
                fun start(tokens: Int?) = Engine(
                    EngineConfig(
                        modelPath = file.absolutePath,
                        backend = if (gpu) Backend.GPU() else Backend.CPU(threadCount = cpuThreads),
                        maxNumTokens = tokens,
                        cacheDir = ctx.cacheDir.absolutePath
                    )
                ).also { it.initialize() }
                // E4B is a much bigger file, so it gets a smaller window increase than E2B (RAM).
                val want = if (file.length() > 3_000_000_000L) 5120 else 6144
                engine = try { start(want) } catch (t: Exception) { start(null) }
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
    }

    private fun clean(history: List<Pair<Boolean, String>>): List<Pair<Boolean, String>> {
        val out = ArrayList<Pair<Boolean, String>>()
        for (p in history.takeLast(12)) {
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
        return out.asReversed().map { it.first to it.second.take(900) }
            .takeWhile { used += it.second.length; used <= 3000 }.asReversed().dropWhile { !it.first }
    }

    /** Streams reply pieces to [onToken] on the main thread. Cancel the calling coroutine to stop. */
    suspend fun generate(
        history: List<Pair<Boolean, String>>,
        prompt: String,
        system: String,
        tools: List<ToolProvider> = emptyList(),
        onToken: (String) -> Unit
    ) {
        gate.withLock {
        val e = engine ?: throw IllegalStateException("Module load nahi hai")
        withContext(Dispatchers.Default) {
            var emitted = false
            suspend fun attempt(past: List<Pair<Boolean, String>>) {
                val initial = past.map { (user, text) ->
                    if (user) Message.user(text) else Message.model(text)
                }
                val config = ConversationConfig(
                    systemInstruction = Contents.of(system),
                    initialMessages = initial,
                    tools = tools,
                    // Tool calls need exact URLs/queries, so be less "creative" when tools are on.
                    samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = if (tools.isEmpty()) 0.8 else 0.3)
                )
                e.createConversation(config).use { conversation ->
                    try {
                        conversation.sendMessageAsync(prompt).collect { message ->
                            val piece = message.toString()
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
                attempt(clean(history))
            } catch (c: CancellationException) {
                throw c
            } catch (t: Exception) {
                // The window was full before the answer began: try once more without the old turns instead of showing an error.
                if (emitted || !Actions.isOverflow(t.message)) throw t
                attempt(emptyList())
            }
        }
        }
    }
}
