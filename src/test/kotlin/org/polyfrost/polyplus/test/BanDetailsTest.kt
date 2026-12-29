package org.polyfrost.polyplus.test

//? if > 1.8.9 {
import com.mojang.authlib.minecraft.BanDetails
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.polyfrost.gradle.test.TestBootstrap
import org.polyfrost.polyplus.client.launcher.SessionRefresh
import java.time.Duration
import java.time.Instant
import java.util.UUID

class BanDetailsTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun setupEnvironment() {
            TestBootstrap.run()
        }

        private fun loginFailed(key: String): Component =
            Component.translatable("disconnect.loginFailedInfo", Component.translatable(key))

        private fun ban(expires: Instant?) = BanDetails(UUID.randomUUID(), expires, "1", "Hate speech")
    }

    private val banned = loginFailed("disconnect.loginFailedInfo.userBanned")

    private fun assertBanText(reason: Component) {
        val contents = reason.contents as? TranslatableContents
        assertTrue(contents?.key == "gui.banned.description", "expected the ban notice, got $reason")
    }

    @Test
    fun `a temporary ban shows the ban notice`() {
        assertBanText(SessionRefresh.withBanDetails(banned) { ban(Instant.now().plus(Duration.ofDays(3))) })
    }

    @Test
    fun `a permanent ban shows the ban notice`() {
        assertBanText(SessionRefresh.withBanDetails(banned) { ban(null) })
    }

    @Test
    fun `an expired or unknown ban keeps the vanilla reason`() {
        assertSame(banned, SessionRefresh.withBanDetails(banned) { ban(Instant.now().minusSeconds(60)) })
        assertSame(banned, SessionRefresh.withBanDetails(banned) { null })
    }

    @Test
    fun `other login failures never look up a ban`() {
        val invalid = loginFailed("disconnect.loginFailedInfo.invalidSession")
        assertSame(invalid, SessionRefresh.withBanDetails(invalid) { error("looked up a ban") })
    }
}
//?}
