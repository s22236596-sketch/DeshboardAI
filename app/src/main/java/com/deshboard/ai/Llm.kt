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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Real on-device inference through Google's LiteRT-LM runtime (.litertlm models, CPU backend).
 * Only one module is loaded at a time to keep RAM use under control.
 */
object Llm {
    var loadedId by mutableStateOf<String?>(null)
        private set
    var loadingId by mutableStateOf<String?>(null)
        private set

    private var engine: Engine? = null

    /** Only one of load / unload / generate touches the native engine at a time (prevents crash on unload while replying). */
    private val gate = Mutex()

    suspend fun load(ctx: Context, module: ModuleInfo, file: File) {
        if (!file.exists()) throw IllegalStateException("Model file nahi mili: ${file.name}")
        loadingId = module.id
        try {
            gate.withLock {
              withContext(Dispatchers.Default) {
                closeEngine()
                val e = Engine(
                    EngineConfig(
                        modelPath = file.absolutePath,
                        backend = Backend.CPU(),
                        cacheDir = ctx.cacheDir.absolutePath
                    )
                )
                e.initialize()
                engine = e
              }
            }
            loadedId = module.id
        } catch (t: Throwable) {
            loadedId = null
            throw t
        } finally {
            loadingId = null
        }
    }

    suspend fun unload() {
        gate.withLock { closeEngine() }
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
        return out
    }

    /** Streams reply pieces to [onToken] on the main thread. Cancel the calling coroutine to stop. */
    suspend fun generate(
        history: List<Pair<Boolean, String>>,
        prompt: String,
        system: String,
        onToken: (String) -> Unit
    ) {
        gate.withLock {
        val e = engine ?: throw IllegalStateException("Module load nahi hai")
        withContext(Dispatchers.Default) {
            val initial = clean(history).map { (user, text) ->
                if (user) Message.user(text) else Message.model(text)
            }
            val config = ConversationConfig(
                systemInstruction = Contents.of(system),
                initialMessages = initial,
                samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.8)
            )
            e.createConversation(config).use { conversation ->
                try {
                    conversation.sendMessageAsync(prompt).collect { message ->
                        val piece = message.toString()
                        withContext(Dispatchers.Main.immediate) { onToken(piece) }
                    }
                } catch (c: CancellationException) {
                    try { conversation.cancelProcess() } catch (_: Throwable) { }
                    throw c
                }
            }
        }
        }
    }
}
