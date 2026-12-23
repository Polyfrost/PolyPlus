package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.onboarding.flow.ScreensWarmUp
import java.nio.file.Files
import kotlin.io.path.createDirectories
import kotlin.io.path.createFile

class ScreensWarmUpTest {
    @Test
    fun `finds the classes in a folder and below it, and nothing else`() {
        val root = Files.createTempDirectory("warm-up")
        try {
            root.resolve("realms").createDirectories()
            listOf("Shell.class", "Shell\$1.class", "realms/Realms.class", "icon.svg").forEach { root.resolve(it).createFile() }
            assertEquals(
                listOf("a.b.screens.Shell", "a.b.screens.Shell\$1", "a.b.screens.realms.Realms").sorted(),
                ScreensWarmUp.classNames(root, "a/b/screens"),
            )
            assertEquals(
                listOf("a.b.screens.Shell", "a.b.screens.Shell\$1").sorted(),
                ScreensWarmUp.classNames(root, "a/b/screens", depth = 1),
            )
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
