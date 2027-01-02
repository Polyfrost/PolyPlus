package org.polyfrost.polyplus.test

import net.minecraft.client.Minecraft
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.polyfrost.polyplus.client.launcher.LauncherAccountStore.StoredAccount
import org.polyfrost.polyplus.client.launcher.OneLauncherAccounts
import org.polyfrost.polyplus.client.launcher.SessionAccounts
import sun.misc.Unsafe
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.util.UUID

class OneLauncherAccountsTest {
    private val launched = UUID(0L, 1L)
    private val other = UUID(0L, 2L)

    private val instance = Minecraft::class.java.declaredFields
        .single { Modifier.isStatic(it.modifiers) && it.type == Minecraft::class.java }
        .apply { isAccessible = true }

    @BeforeEach
    fun launch(@TempDir directory: File) {
        // the game directory comes first in the search for the account file, so this never finds a real one
        directory.resolve("auth.json").writeText(
            """{"users": {"$launched": {"id": "$launched", "username": "Launched"}, "$other": {"id": "$other", "username": "Other"}}, "default_user": "$launched"}""",
        )
        val unsafe = Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null) as Unsafe
        val minecraft = unsafe.allocateInstance(Minecraft::class.java)
        Minecraft::class.java.declaredFields
            .filter { !Modifier.isStatic(it.modifiers) && it.type == File::class.java }
            .forEach { it.apply { isAccessible = true }.set(minecraft, directory) }
        instance.set(null, minecraft)

        session("captured").setBoolean(null, true)
        session("dismissed").setBoolean(null, false)
        session("launchAccount").set(null, StoredAccount("$launched", "Launched"))
        SessionAccounts.markActive("$launched")
    }

    @AfterEach
    fun quit() {
        instance.set(null, null)
        session("captured").setBoolean(null, false)
        session("launchAccount").set(null, null)
        session("activeId").set(null, null)
    }

    private fun session(name: String): Field = SessionAccounts::class.java.getDeclaredField(name).apply { isAccessible = true }

    @Test
    fun `removing the account the game was started with takes one try`() {
        assertTrue(OneLauncherAccounts.remove(launched))

        assertEquals(listOf(other), OneLauncherAccounts.list().map { it.id })
    }

    @Test
    fun `signing in again to the account in use also signs the game in again`() {
        assertEquals(listOf("new"), tokensAppliedBySigningInTo(launched))
    }

    @Test
    fun `signing in to another account leaves the game alone`() {
        assertEquals(emptyList<String>(), tokensAppliedBySigningInTo(other))
    }

    private fun tokensAppliedBySigningInTo(id: UUID): List<String> = buildList {
        val _ = OneLauncherAccounts.saveLogin(StoredAccount("$id", "Name", accessToken = "new")) { add(it.accessToken) }
    }
}
