package app.awavenue.c001apk.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class HistoryPreferenceTest {
    private fun item(id: String) = FavHistoryItem(
        id, "user", "昵称", "avatar", "引号\"、换行\n和表情 🥳", "device", 42, 1234,
    )

    @Test
    fun startupLoadAndFirstAccessShareTheSameState() {
        val scope = CoroutineScope(SupervisorJob())
        val started = LinkedBlockingQueue<Thread>()
        val loads = AtomicInteger()
        val existing = mapOf("old" to item("old"))
        val saved = LinkedBlockingQueue<String>()
        try {
            val preference = HistoryPreference(scope, load = {
                loads.incrementAndGet()
                started.add(Thread.currentThread())
                existing
            }, persist = { saved.add(it) })
            assertNotSame(Thread.currentThread(), checkNotNull(started.poll(5, TimeUnit.SECONDS)))
            assertEquals(existing, preference.entries)
            preference.entries = preference.entries + ("new" to item("new"))
            assertTrue("old" in preference.entries)
            val json = checkNotNull(saved.poll(5, TimeUnit.SECONDS))
            assertEquals(setOf("old", "new"), Json.parseToJsonElement(json).jsonObject.keys)
            assertEquals(1, loads.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun slowWriteCannotOverwriteANewerClearOrRestore() {
        val scope = CoroutineScope(SupervisorJob())
        val resume = CountDownLatch(1)
        val writes = LinkedBlockingQueue<Pair<Thread, String>>()
        val preference = HistoryPreference(scope, load = { emptyMap() }) { raw ->
            writes.add(Thread.currentThread() to raw)
            resume.await(5, TimeUnit.SECONDS)
        }
        fun next(): Map<String, FavHistoryItem> {
            val (thread, raw) = checkNotNull(writes.poll(5, TimeUnit.SECONDS))
            assertNotSame(Thread.currentThread(), thread)
            return Json.parseToJsonElement(raw).jsonObject.mapValues { FavHistoryItem.fromJson(it.value.jsonObject) }
        }
        try {
            val first = mapOf("1" to item("1"))
            preference.entries = first
            assertEquals(first, next())
            // The first write is still in flight. Only the final pending snapshot matters.
            preference.entries = first + ("2" to item("2"))
            preference.entries = emptyMap()
            resume.countDown()
            assertEquals(emptyMap<String, FavHistoryItem>(), next())
            val restored = mapOf("3" to item("3"))
            preference.entries = restored
            assertEquals(restored, next())
        } finally {
            resume.countDown()
            scope.cancel()
        }
    }
}
