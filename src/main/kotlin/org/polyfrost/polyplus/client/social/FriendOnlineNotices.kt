package org.polyfrost.polyplus.client.social

import org.polyfrost.compose.minecraft.mc.McPlayerFaces
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.oneconfig.api.notifications.v1.Notification
import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import org.polyfrost.oneconfig.api.notifications.v1.NotificationsManager
import org.polyfrost.polyplus.client.gui.lobbysocial.seedOf
import org.polyfrost.polyplus.client.network.http.responses.PlayerStatus

internal object FriendOnlineNotices {
    private const val GROUP_WINDOW_MS = 10_000L
    private const val NAMES_SHOWN = 3
    private const val HEADS_SHOWN = 3
    private const val HEAD_SIDE = 32
    private const val HEAD_STEP = 22
    private const val SOURCE = "PolyPlus"
    private const val SOURCE_ICON_PATH = "/assets/polyplus/modicons/polyplus.svg"
    private const val SOURCE_ICON_PIXELS = 32
    private const val SOURCE_ICON_RGB = 0x78828F

    private class Batch(val startedAt: Long, val notification: Notification, val players: MutableList<String>) {
        var faces: List<PolyBitmap?> = emptyList()
    }

    private val sourceIcon: PolyBitmap? by lazy { Notifications.icon(SOURCE_ICON_PATH, SOURCE_ICON_PIXELS)?.let(::recolor) }

    @Volatile
    private var batch: Batch? = null

    fun onCameOnline(notifyOnline: Boolean, bestFriend: Boolean, player: String, status: PlayerStatus) {
        if (!allowed(notifyOnline, bestFriend, player)) return
        if (!NotificationDedup.shouldNotify("friend_online:${player.lowercase()}")) return
        val now = System.currentTimeMillis()
        val open = batch?.takeIf { now - it.startedAt <= GROUP_WINDOW_MS && NotificationsManager.contains(it.notification) }
        if (open != null) {
            synchronized(open) {
                if (open.players.none { it.equals(player, ignoreCase = true) }) open.players += player
                refresh(open)
            }
            PlayerNamesRepository.whenResolved(player) { synchronized(open) { refresh(open) } }
            return
        }
        val players = mutableListOf(player)
        val single = singleText(player, status)
        val face = McPlayerFaces.face(seedOf(player))
        val notification = Notifications.builder(single.first, single.second)
            .icon(face)
            .source(SOURCE, sourceIcon)
            .duration(GROUP_WINDOW_MS)
            .onClick { clicked(players) }
            .send()
        val fresh = Batch(now, notification, players).also { it.faces = listOf(face) }
        batch = fresh
        PlayerNamesRepository.whenResolved(player) { synchronized(fresh) { refresh(fresh, status) } }
    }

    private fun allowed(notifyOnline: Boolean, bestFriend: Boolean, player: String): Boolean {
        val settings = SocialSettingsRepository.current
        return when {
            !settings.notifyFriendsOnline -> false
            PlayerStatusRepository.status.value == PlayerStatus.Busy -> false
            !notifyOnline -> false
            settings.notifyBestFriendsOnly && !bestFriend -> false
            FriendsRepository.isBlocked(player) -> false
            else -> true
        }
    }

    private fun clicked(players: List<String>) {
        val only = players.singleOrNull()
        SocialJumps.go(if (only != null) SocialJump.Chat(only) else SocialJump.OnlineFriends(players.toList()))
    }

    private fun singleText(player: String, status: PlayerStatus): Pair<String, String> {
        val name = PlayerNamesRepository.nameOr(player)
        val title = if (status == PlayerStatus.Mobile) "$name is on mobile" else "$name is online"
        return title to "Click to message"
    }

    private fun refresh(batch: Batch, status: PlayerStatus = PlayerStatus.Online) {
        val players = batch.players
        refreshIcon(batch)
        if (players.size == 1) {
            val (title, message) = singleText(players.first(), status)
            batch.notification.update(title = title, message = message)
            return
        }
        val names = players.map(PlayerNamesRepository::nameOr)
        val shown = names.take(NAMES_SHOWN)
        val rest = names.size - shown.size
        val message = when {
            rest > 0 -> shown.joinToString(", ") + " and $rest more"
            else -> shown.dropLast(1).joinToString(", ") + " and " + shown.last() + " · Click to see them"
        }
        batch.notification.update(title = "${players.size} friends came online", message = message)
    }

    private fun refreshIcon(batch: Batch) {
        val faces = batch.players.take(HEADS_SHOWN).map { McPlayerFaces.face(seedOf(it)) }
        if (faces.size == batch.faces.size && faces.indices.all { faces[it] === batch.faces[it] }) return
        batch.faces = faces
        batch.notification.updateIcon(if (faces.size == 1) faces.first() else stacked(faces.filterNotNull()))
    }

    private fun stacked(faces: List<PolyBitmap>): PolyBitmap? {
        val usable = faces.filter { it.width > 0 && it.height > 0 }
        if (usable.size <= 1) return usable.firstOrNull()
        val width = HEAD_SIDE + HEAD_STEP * (usable.size - 1)
        val out = ByteArray(width * HEAD_SIDE * 4)
        usable.forEachIndexed { index, face ->
            val left = index * HEAD_STEP
            for (y in 0 until HEAD_SIDE) {
                val sy = y * face.height / HEAD_SIDE
                for (x in 0 until HEAD_SIDE) {
                    val src = (sy * face.width + x * face.width / HEAD_SIDE) * 4
                    if (face.pixels[src + 3].toInt() == 0) continue
                    face.pixels.copyInto(out, (y * width + left + x) * 4, src, src + 4)
                }
            }
        }
        return PolyBitmap(width, HEAD_SIDE, out)
    }

    private fun recolor(mask: PolyBitmap): PolyBitmap {
        val px = mask.pixels.copyOf()
        for (i in px.indices step 4) {
            px[i] = (SOURCE_ICON_RGB shr 16).toByte()
            px[i + 1] = (SOURCE_ICON_RGB shr 8 and 0xFF).toByte()
            px[i + 2] = (SOURCE_ICON_RGB and 0xFF).toByte()
        }
        return PolyBitmap(mask.width, mask.height, px)
    }
}
