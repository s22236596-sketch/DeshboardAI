package com.deshboard.ai.web

import java.util.concurrent.ConcurrentHashMap

/** Downloads running inside the app, so any screen (or a chat command) can show and cancel them. */
object Transfers {
    const val CANCELLED = "Download cancel kar diya gaya."

    class T(val url: String) {
        @Volatile var name = ""
        @Volatile var done = 0L
        @Volatile var total = -1L
        @Volatile var cancelled = false
    }

    private val map = ConcurrentHashMap<String, T>()

    fun begin(url: String, name: String): T = T(url).also { it.name = name; map[url] = it }

    fun end(t: T) {
        map.remove(t.url, t)
    }

    /** Running and not yet cancelled. */
    fun active(): List<T> = map.values.filter { !it.cancelled }.sortedBy { it.name }

    /** The copy loop sees the flag, stops and deletes the half file. */
    fun cancel(url: String): Boolean {
        val t = map[url] ?: return false
        t.cancelled = true
        return true
    }

    fun cancelAll(): List<String> = active().map { cancel(it.url); it.name }
}
