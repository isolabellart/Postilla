package com.darkwisp.app.repo

/** Access only under the repository pending lock. */
internal class DeferredInbox<T>(private val capacity: Int = 512) {
    private val entries = linkedMapOf<String, T>()
    fun offer(id: String, item: T, generation: Long, current: Long) {
        if (generation != current) return
        entries[id] = item
        if (entries.size > capacity) entries.remove(entries.keys.first())
    }
    fun containsKey(id: String) = entries.containsKey(id)
    fun drain(): List<T> = entries.values.toList().also { clear() }
    fun clear() = entries.clear()
}
