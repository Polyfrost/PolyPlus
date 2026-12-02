package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.polyfrost.polyplus.client.social.SupportRepository
import java.io.File

class SupportLogTest {
    @Test
    fun keepsLastLines() {
        val text = (1..SupportRepository.MAX_LOG_LINES + 10).joinToString("\n") { "line $it" }
        val trimmed = SupportRepository.trim(text).lines()
        assertEquals(SupportRepository.MAX_LOG_LINES, trimmed.size)
        assertEquals("line 11", trimmed.first())
    }

    @Test
    fun dropsPartialLineWhenCutByBytes(@TempDir dir: File) {
        val line = "x".repeat(1023) + "\n"
        val file = File(dir, "latest.log").apply { writeText("partial" + line.repeat((SupportRepository.MAX_LOG_BYTES / line.length).toInt() + 2)) }
        val tail = SupportRepository.readTail(file)
        assertTrue(tail.length <= SupportRepository.MAX_LOG_BYTES)
        assertTrue(tail.lines().all { it.isEmpty() || it == "x".repeat(1023) })
    }

    @Test
    fun redactsSecrets() {
        val log = """
            [main/INFO]: Launching with --username Steve --accessToken eyJhbGciOi.eyJzdWIiOi.c2lnbmF0dXJl --uuid abc
            [main/INFO]: Session ID is token:0123456789abcdef:abc
            Authorization: Bearer abcDEF123
            refresh_token="r3fr3sh"
            token=opaquevalue1 and {"token":"opaquevalue2"} and {"apiKey": "opaquevalue3"} and client_secret: 'opaquevalue4'
            Loading C:\Users\Jane Doe\AppData\.minecraft and c:/users/jane doe/game and user Jane Doe here
            Contact me at john.doe@example.com
            args --password hunter2 --session abc123 --api-key "zebra quokka" --clientSecret 'lemur ibis'
            password="walrus narwhal" and secret: 'otter heron' and {"session": "badger stoat"}
            Keep net.minecraft.Foo@1a2b3c4d and sodium@0.5.8 and 192.168.1.4 and 1.21.11.2
        """.trimIndent()
        val out = SupportRepository.redact(log, home = "C:\\Users\\Jane Doe", user = "Jane Doe", player = "Steve")
        listOf("eyJ", "0123456789abcdef", "abcDEF123", "r3fr3sh", "opaquevalue", "Jane", "jane", "john.doe@example.com", "Steve",
            "hunter2", "abc123", "zebra", "quokka", "lemur", "ibis", "walrus", "narwhal", "otter", "heron", "badger", "stoat").forEach {
            assertTrue(it !in out, "leaked $it in:\n$out")
        }
        assertTrue("Doe" !in out && "doe" !in out, out)
        assertTrue("--password <redacted> --session <redacted>" in out && "password=<redacted> and" in out, out)
        assertTrue("--username <player>" in out && "Foo@1a2b3c4d" in out && "sodium@0.5.8" in out && "1.21.11.2" in out, out)
    }

    @Test
    fun redactsLongLinesQuickly() {
        val line = "a-".repeat(500_000) + "x".repeat(1_000_000)
        val start = System.nanoTime()
        SupportRepository.redact(line, home = null, user = null, player = null)
        assertTrue(System.nanoTime() - start < 5_000_000_000L, "redaction too slow")
    }

    @Test
    fun redactsRepeatedJwtPrefixesQuickly() {
        val text = "eyJ".repeat(1_000_000) + "\n" + " eyJ".repeat(500_000) + "\n" + "eyJa.".repeat(500_000)
        val start = System.nanoTime()
        SupportRepository.redact(text, home = null, user = null, player = null)
        assertTrue(System.nanoTime() - start < 5_000_000_000L, "redaction too slow")
    }

    @Test
    fun redactsUnclosedQuotesQuickly() {
        val text = "password=\"".repeat(400_000) + "\n" + "token='a \"".repeat(400_000) + "\n" +
            "--session \"" + "x ".repeat(1_000_000) + "\n" + "-".repeat(2_000_000) + "\n" + "--tokentoken".repeat(200_000)
        val start = System.nanoTime()
        SupportRepository.redact(text, home = null, user = null, player = null)
        assertTrue(System.nanoTime() - start < 5_000_000_000L, "redaction too slow")
    }
}
