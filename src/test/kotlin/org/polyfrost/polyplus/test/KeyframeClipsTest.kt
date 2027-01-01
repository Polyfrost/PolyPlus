package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.compat.replay.KeyframeReplays
import org.polyfrost.polyplus.compat.replay.ReplayEntry
import java.nio.file.Path

class KeyframeClipsTest {
    class Summary(val name: String, val startTick: Int) {
        val isPlayable = true
        val durationTicks = 20
        val thumbnailJpeg: ByteArray? = null
    }

    // stands in for Keyframe's Java API class, so the static methods, their parameters and constant answers must stay as they are
    @Suppress("UtilityClassWithPublicConstructor", "FunctionOnlyReturningConstant", "UnusedParameter")
    open class OldKeyframe {
        companion object {
            val opened = mutableListOf<String>()

            @JvmStatic fun isRecording() = false

            @JvmStatic fun isPaused() = false

            @JvmStatic fun canRecord() = false

            @JvmStatic fun recordedTicks() = 0

            @JvmStatic fun toggleRecording() = Unit

            @JvmStatic fun togglePause() = Unit

            @JvmStatic fun cancelRecording() = Unit

            @JvmStatic fun recordingsDirectory(): Path = Path.of("recordings")

            @JvmStatic fun clipsDirectory(): Path = Path.of("clips")

            @JvmStatic fun isReplaying() = false

            @JvmStatic fun openEditor() = Unit

            @JvmStatic fun openEditor(recording: Path) { opened += "$recording" }

            @JvmStatic fun scan(recording: Path, protocol: Int) = Summary("$recording on $protocol", 0)
        }
    }

    // stands in for the same class with the clip methods, so their parameters must match what Api looks up
    @Suppress("UnusedParameter")
    class NewKeyframe : OldKeyframe() {
        companion object {
            @JvmStatic fun openEditor(recording: Path, startTick: Int) { opened += "$recording from $startTick" }

            @JvmStatic fun scanClips(recording: Path, protocol: Int) = listOf(Summary("first on $protocol", 100), Summary("second on $protocol", 1400))
        }
    }

    private val file = Path.of("a.clip.pbrm")

    @BeforeEach
    fun reset() = OldKeyframe.opened.clear()

    private fun listAndOpen(type: Class<*>): List<ReplayEntry> {
        val api = KeyframeReplays.Api(type)
        return KeyframeReplays.read(api, file, 5L, 10L, 7).onEach { KeyframeReplays.open(api, it) }
    }

    @Test
    fun `each clip in a file is listed and opened by itself`() {
        val entries = listAndOpen(NewKeyframe::class.java)

        assertEquals(listOf("second on 7", "first on 7"), entries.map { it.name })
        assertEquals(2, entries.map { it.key }.distinct().size)
        assertEquals(listOf("$file from 1400", "$file from 100"), OldKeyframe.opened)
    }

    @Test
    fun `a Keyframe without the clip API still lists and opens whole files`() {
        val entries = listAndOpen(OldKeyframe::class.java)

        assertEquals(listOf("$file on 7"), entries.map { it.name })
        assertEquals(listOf("$file"), OldKeyframe.opened)
    }
}
