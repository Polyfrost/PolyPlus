@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.ping

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.RadialMenuItem
import org.polyfrost.polyplus.client.gui.HudRadialMenu
import org.polyfrost.polyplus.client.gui.WheelOverlay
import org.polyfrost.polyplus.client.gui.WheelSession
import org.polyfrost.polyplus.client.gui.isMinecraftTheme

internal object PingWheel {
    fun open(): Boolean {
        val target = PingTargeting.raycast(1f)
        val title = PingTargeting.wheelLabel(target?.label, target?.target) ?: "Ping"
        val shared = PartyPings.sharesPings().toString()
        return WheelOverlay.open(
            WheelSession(
                held = PingInput::isHeld,
                onPick = { index -> PingInput.sendFromWheel(WHEEL_KINDS[index], target) },
                replay = listOf(PING, title, shared),
                content = { session -> PingWheelContent(session, title, shared.toBoolean()) },
            ),
        )
    }
}

internal object PingReplyWheel {
    fun open(ping: Ping): Boolean {
        val current = PartyPings.myReply(ping.id)
        val subtitle = PingTargeting.wheelLabel(ping.label, ping.target) ?: ping.kind.title
        return WheelOverlay.open(
            WheelSession(
                held = PingInput::isHeld,
                onPick = { index -> PingInput.replyFromWheel(ping, WHEEL_REPLIES[index]) },
                replay = listOf(REPLY, subtitle, current?.name.orEmpty()),
                content = { session -> PingReplyContent(session, subtitle, current) },
            ),
        )
    }
}

private const val PING = "ping"
private const val REPLY = "ping_reply"

internal fun replayContent(replay: List<String>): (@Composable (WheelSession) -> Unit)? {
    if (replay.size != 3) return null
    val (kind, text, extra) = replay
    val reply = PingReply.entries.firstOrNull { it.name == extra }
    return when (kind) {
        PING -> @Composable { session: WheelSession -> PingWheelContent(session, text, extra.toBoolean()) }
        REPLY -> @Composable { session: WheelSession -> PingReplyContent(session, text, reply) }
        else -> null
    }
}

@Composable
private fun PingReplyContent(session: WheelSession, subtitle: String, current: PingReply?) {
    val pixel = isMinecraftTheme
    val entries = remember(pixel, current) {
        WHEEL_REPLIES.map { reply ->
            RadialMenuItem(
                label = reply.title,
                detail = if (reply == current) "Pick again to take it back" else reply.hint,
                dot = Color(0xFF000000.toInt() or reply.color),
                drawIcon = { size, ink -> drawReplyIcon(reply, size, ink, pixel) },
            )
        }
    }
    HudRadialMenu(
        items = entries,
        session = session,
        title = "Reply",
        subtitle = subtitle,
    )
}

@Composable
private fun PingWheelContent(session: WheelSession, title: String, shared: Boolean) {
    val pixel = isMinecraftTheme
    val entries = remember(pixel) {
        WHEEL_KINDS.map { kind ->
            RadialMenuItem(
                label = kind.title,
                detail = kind.hint,
                dot = Color(0xFF000000.toInt() or kind.color),
                drawIcon = { size, ink -> drawPingIcon(kind, size, ink, pixel) },
            )
        }
    }
    HudRadialMenu(
        items = entries,
        session = session,
        title = title,
        subtitle = if (shared) "Your party sees this" else "Only you see this",
    )
}
