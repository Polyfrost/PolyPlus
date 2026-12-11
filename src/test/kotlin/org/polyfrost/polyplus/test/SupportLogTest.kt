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
    fun fitsEncodedUploadLimit() {
        val line = "/".repeat(1023)
        val text = (1..SupportRepository.MAX_LOG_BYTES / 1024).joinToString("\n") { line }
        val fitted = SupportRepository.fitUpload(text)
        assertTrue(SupportRepository.formEncodedSize(text) > SupportRepository.MAX_UPLOAD_BYTES)
        assertTrue(SupportRepository.formEncodedSize(fitted) <= SupportRepository.MAX_UPLOAD_BYTES)
        assertTrue(fitted.lines().all { it == line })
        assertEquals("a b\nc", SupportRepository.fitUpload("a b\nc"))
    }

    @Test
    fun skipsOversizedLine() {
        val huge = "/".repeat(4 * 1024 * 1024)
        assertEquals("first\nlast", SupportRepository.fitUpload("first\n$huge\nlast"))
        assertEquals("first", SupportRepository.fitUpload("first\n$huge"))
    }

    @Test
    fun redactsRestOfLineAfterSecretKey() {
        val log = listOf(
            "password=\"" + "a".repeat(1100) + " leaked1\" after",
            "token='open leaked2",
            "password=,topsecret1",
            "password=part,topsecret2",
            "{\"secret\": \"a\\\"b\", \"x\": \"topsecret3\"}",
            "--session one two topsecret4",
            "token:",
            "next line",
        ).joinToString("\n")
        val out = SupportRepository.redact(log, home = null, user = null, player = null)
        assertEquals(
            listOf(
                "password=<redacted>",
                "token=<redacted>",
                "password=<redacted>",
                "password=<redacted>",
                "{\"secret\": <redacted>",
                "--session <redacted>",
                "token:<redacted>",
                "next line",
            ).joinToString("\n"),
            out,
        )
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
            args --password hunter2 --session abc123 --api-key "zebra quokka" --clientSecret 'lemur ibis' --xuid=xu1d555 --clientId=cl1d777 --xuid xu1d888
            password="walrus narwhal" and secret: 'otter heron' and {"session": "badger stoat"}
            password="seal\" puffin" and {"token": "kiwi\"emu"} and Authorization: Basic dXNlcjpwYXNz and {"Authorization": "Basic Zm9vOmJhcg=="}
            Authorization: Bot mDQ5NjY.bot-tok and Authorization: token gho_pqr789 and Authorization: rawtok456
            Authorization: rawtok789 more text
            {"Authorization": "Bot mDQ5NjZ.bot-tok2"}
            Using basic rendering
            Keep net.minecraft.Foo@1a2b3c4d and sodium@0.5.8 and 192.168.1.4 and 1.21.11.2
        """.trimIndent()
        val out = SupportRepository.redact(log, home = "C:\\Users\\Jane Doe", user = "Jane Doe", player = "Steve")
        listOf("eyJ", "0123456789abcdef", "abcDEF123", "r3fr3sh", "opaquevalue", "Jane", "jane", "john.doe@example.com", "Steve",
            "hunter2", "abc123", "zebra", "quokka", "lemur", "ibis", "walrus", "narwhal", "otter", "heron", "badger", "stoat",
            "seal", "puffin", "kiwi", "emu", "dXNlcjpwYXNz", "Zm9vOmJhcg", "mDQ5NjY", "bot-tok", "pqr789", "rawtok456", "rawtok789", "more text", "xu1d555", "cl1d777", "xu1d888").forEach {
            assertTrue(it !in out, "leaked $it in:\n$out")
        }
        assertTrue("Doe" !in out && "doe" !in out, out)
        assertTrue("args --password <redacted>\n" in out && "\npassword=<redacted>\n" in out, out)
        assertTrue("--username <player>" in out && "Foo@1a2b3c4d" in out && "sodium@0.5.8" in out && "1.21.11.2" in out, out)
        assertTrue("Authorization: <redacted>\n" in out && "{\"Authorization\": <redacted>" in out && "Using basic rendering" in out, out)
    }

    @Test
    fun redactsLongLinesQuickly() {
        val line = "a-".repeat(500_000) + "x".repeat(1_000_000)
        val start = System.nanoTime()
        SupportRepository.redact(line, home = null, user = null, player = null)
        assertTrue(System.nanoTime() - start < 30_000_000_000L, "redaction too slow")
    }

    @Test
    fun redactsRepeatedJwtPrefixesQuickly() {
        val text = "eyJ".repeat(1_000_000) + "\n" + " eyJ".repeat(500_000) + "\n" + "eyJa.".repeat(500_000)
        val start = System.nanoTime()
        SupportRepository.redact(text, home = null, user = null, player = null)
        assertTrue(System.nanoTime() - start < 30_000_000_000L, "redaction too slow")
    }

    @Test
    fun redactsRepeatedKeysQuickly() {
        val text = "password=\"".repeat(400_000) + "\n" + "token='a \"".repeat(400_000) + "\n" +
            "--session \"" + "x ".repeat(1_000_000) + "\n" + "-".repeat(2_000_000) + "\n" + "--tokentoken".repeat(200_000) + "\n" +
            "password=\"\\\"".repeat(400_000)
        val start = System.nanoTime()
        SupportRepository.redact(text, home = null, user = null, player = null)
        assertTrue(System.nanoTime() - start < 30_000_000_000L, "redaction too slow")
    }
}
