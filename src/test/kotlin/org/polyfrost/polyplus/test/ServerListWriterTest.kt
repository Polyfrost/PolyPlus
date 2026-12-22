package org.polyfrost.polyplus.test

//? if > 1.8.9 {
import net.minecraft.nbt.CompoundTag
//?} else {
/*import net.minecraft.nbt.NbtCompound as CompoundTag
*///?}
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.featured.ServerListWriter
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class ServerListWriterTest {
    @Test
    fun `loads see the newest save while an older write is running`() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val done = CountDownLatch(1)
        val written = CopyOnWriteArrayList<String>()
        val newest = CompoundTag()

        ServerListWriter.submit(CompoundTag()) {
            started.countDown()
            release.await()
            written.add("first")
        }
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS))
            ServerListWriter.submit(CompoundTag()) { written.add("superseded") }
            ServerListWriter.submit(newest) {
                written.add("newest")
                done.countDown()
            }
            assertSame(newest, ServerListWriter.pending())
        } finally {
            release.countDown()
        }
        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertEquals(listOf("first", "newest"), written)
    }
}
