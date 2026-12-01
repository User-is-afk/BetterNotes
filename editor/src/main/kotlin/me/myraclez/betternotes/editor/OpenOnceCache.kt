package me.myraclez.betternotes.editor

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * Opens each key once and keeps the result until [close]. A key whose open returned null is not tried again, so a
 * damaged file costs one failed open, not one per tile. Free of Android types so it can be unit-tested.
 */
internal class OpenOnceCache<T : Any>(
    private val open: suspend (String) -> T?,
    private val release: (T) -> Unit,
) {
    private val lock = Mutex()
    private val opened = ConcurrentHashMap<String, T>()
    private val failed = HashSet<String>()

    @Volatile
    private var closed = false

    /** The open value for `key`, opening it on first use; null if it failed or the cache is closed. */
    suspend fun get(key: String): T? = lock.withLock {
        if (closed || key in failed) return@withLock null
        opened[key]?.let { return@withLock it }
        val value = open(key)
        when {
            value == null -> {
                failed += key
                null
            }
            closed -> {
                release(value) // Closed while this one opened.
                null
            }
            else -> value.also { opened[key] = it }
        }
    }

    /**
     * Puts a value opened elsewhere in place of whatever `key` had, a failure included: after the user typed the
     * password of a protected PDF. Released at once if the cache is already closed.
     */
    suspend fun replace(key: String, value: T) = lock.withLock {
        if (closed) {
            release(value)
            return@withLock
        }
        failed -= key
        opened.put(key, value)?.let(release)
    }

    /** Releases everything opened so far and refuses later gets. Returns at once. */
    fun close() {
        closed = true
        opened.values.forEach(release)
        opened.clear()
    }
}
