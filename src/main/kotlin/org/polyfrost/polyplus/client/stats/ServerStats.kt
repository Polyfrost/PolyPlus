package org.polyfrost.polyplus.client.stats

import net.minecraft.client.Minecraft
//? if > 1.8.9 {
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket
//?} else {
/*import net.minecraft.network.packet.s2c.play.ChatMessageS2CPacket
import net.minecraft.network.packet.s2c.play.TitlesS2CPacket
import net.minecraft.text.Text as Component
import net.minecraft.text.TranslatableText
*///?}
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.PacketEvent
import java.util.concurrent.ConcurrentLinkedQueue

internal class ServerCounts(
    val deaths: Long = 0L,
    val playerKills: Long = 0L,
) {
    val empty: Boolean get() = deaths == 0L && playerKills == 0L

    operator fun plus(other: ServerCounts) = ServerCounts(deaths + other.deaths, playerKills + other.playerKills)
}

internal object PitLines {
    private val KILL = Regex("^(?:(?:DOUBLE|TRIPLE|QUADRA|PENTA|MULTI) )?KILL! (?:\\(\\d+\\) )?on (?:\\[[^\\]]*] )*([A-Za-z0-9_]{1,16})(?: |$)")
    private val DEATH = Regex("^DEATH!(?: |$)")

    fun killVictim(line: String): String? = KILL.find(line)?.groupValues?.get(1)

    fun isDeath(line: String): Boolean = DEATH.containsMatchIn(line)
}

internal object ServerStats {
    private const val DEATH_GAP_MILLIS = 4_000L
    private const val KILL_DEDUPE_MILLIS = 5_000L
    private val FORMATTING = Regex("§.")
    private val SPACES = Regex("[\\s\\p{Z}​-‍﻿]+")
    private val LEADING_SYMBOLS = Regex("^[^\\p{L}]+")
    private const val SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ"
    private val DEATH_TITLE = Regex("^you (have )?died\\b|^you are dead\\b", RegexOption.IGNORE_CASE)
    private val RESPAWN_COUNTDOWN = Regex("^respawning in (\\d+)(\\.{0,3}|…)$", RegexOption.IGNORE_CASE)
    private val RESPAWNED = Regex("^(you have )?respawned[.!]?$", RegexOption.IGNORE_CASE)
    private val NAME = Regex("[A-Za-z0-9_]{2,16}")
    private val NAME_PREFIX = Regex("^(?:\\[[^\\]]*]|[^A-Za-z0-9_])*")
    private val DEATH_VERB = Regex(
        "\\b(slain|killed|shot|knocked|thrown|pushed|into the void|blown up|fell|fireballed|doomed|struck|pummeled|impaled|skewered|squashed|burnt|burned|frozen|stung|finished off|eliminated)\\b",
        RegexOption.IGNORE_CASE,
    )
    private const val CHAT_MARKS = ":<>»"

    private sealed interface Incoming {
        class Title(val text: String) : Incoming
        class Chat(val text: String, val victim: String?, val killer: String?) : Incoming
    }

    private val incoming = ConcurrentLinkedQueue<Incoming>()
    private val recentKills = HashMap<String, Long>()
    private var localDead = false
    private var lastDeathSignal = 0L
    private var inDeath = false
    private var lastCountdown: Int? = null
    private var deaths = 0L
    private var playerKills = 0L

    fun init() {
        eventHandler { event: PacketEvent.Receive ->
            //? if > 1.8.9 {
            when (val packet = event.getPacket<Any>()) {
                is ClientboundSetTitleTextPacket -> incoming += Incoming.Title(packet.text().string)
                is ClientboundSystemChatPacket -> if (!packet.overlay()) incoming += chat(packet.content())
            }
            //?} else {
            /*when (val packet = event.getPacket<Any>()) {
                is TitlesS2CPacket -> if (packet.type == TitlesS2CPacket.Type.TITLE) packet.text?.let { incoming += Incoming.Title(it.string) }
                is ChatMessageS2CPacket -> if (packet.type != 2.toByte()) packet.message?.let { incoming += chat(it) }
            }
            *///?}
        }
    }

    private fun chat(message: Component): Incoming.Chat {
        //? if > 1.8.9 {
        val death = (message.contents as? TranslatableContents)?.takeIf { it.key.startsWith("death.") }
        //?} else {
        /*val death = (message as? TranslatableText)?.takeIf { it.key.startsWith("death.") }
        *///?}
        val args = death?.args
        return Incoming.Chat(message.string, args?.getOrNull(0)?.let(::argName), args?.getOrNull(1)?.let(::argName))
    }

    private fun argName(arg: Any): String? {
        val component = arg as? Component ?: return lastName(arg.toString())
        return component.style.insertion?.takeIf { NAME.matches(it) } ?: lastName(component.string)
    }

    private fun lastName(text: String): String? = NAME.findAll(FORMATTING.replace(text, "")).lastOrNull()?.value

    fun tick(mc: Minecraft) {
        while (true) {
            when (val next = incoming.poll() ?: break) {
                is Incoming.Title -> onTitle(next.text)
                is Incoming.Chat -> onChat(next)
            }
        }
        val player = mc.player
        if (player == null) {
            recentKills.clear()
            localDead = false
        } else if (player.health <= 0f) {
            if (!localDead) {
                localDead = true
                deathSignal()
            }
        } else {
            localDead = false
        }
    }

    fun drain(): ServerCounts {
        val counts = ServerCounts(deaths, playerKills)
        deaths = 0L
        playerKills = 0L
        return counts
    }

    private fun onTitle(text: String) {
        if (DEATH_TITLE.containsMatchIn(titleText(text))) deathSignal()
    }

    private fun onChat(chat: Incoming.Chat) {
        if (chat.victim != null) {
            if (ownNames().any { it.equals(chat.victim, ignoreCase = true) }) deathSignal()
            else if (chat.killer != null && isOnlinePlayer(chat.victim)) countKill(chat.victim, chat.killer)
            return
        }
        val line = FORMATTING.replace(chat.text, "").trim()
        PitLines.killVictim(line)?.let {
            recordKill(it)
            return
        }
        if (PitLines.isDeath(line)) {
            deathSignal()
            return
        }
        val countdown = RESPAWN_COUNTDOWN.find(line)?.groupValues?.get(1)?.toIntOrNull()
        if (countdown != null) {
            deathSignal(countdown)
            return
        }
        if (RESPAWNED.matches(line)) {
            inDeath = false
            lastCountdown = null
            return
        }
        if (line.contains(" by ")) chatKill(line)
    }

    private fun chatKill(line: String) {
        val start = NAME_PREFIX.find(line)?.value?.length ?: 0
        val victim = NAME.matchAt(line, start)?.value ?: return
        val end = start + victim.length
        if (line.getOrNull(end) != ' ') return
        val by = line.indexOf(" by ", end)
        if (by < 0) return
        val how = line.substring(end, by)
        if (how.any { it in CHAT_MARKS } || !DEATH_VERB.containsMatchIn(how)) return
        val after = line.substring(by + 4)
        val killer = NAME.matchAt(after, NAME_PREFIX.find(after)?.value?.length ?: 0)?.value ?: return
        if (ownNames().any { it.equals(victim, ignoreCase = true) }) deathSignal()
        else if (isOnlinePlayer(victim)) countKill(victim, killer)
    }

    private fun countKill(victim: String, killer: String) {
        val own = ownNames()
        if (own.none { it.equals(killer, ignoreCase = true) }) return
        recordKill(victim)
    }

    private fun recordKill(victim: String) {
        val now = System.currentTimeMillis()
        recentKills.entries.removeIf { now - it.value > KILL_DEDUPE_MILLIS }
        if (recentKills.putIfAbsent(victim.lowercase(), now) == null) playerKills++
    }

    private fun deathSignal(countdown: Int? = null) {
        val now = System.currentTimeMillis()
        val previous = lastCountdown
        val restarted = countdown != null && previous != null && countdown > previous
        if (!inDeath || now - lastDeathSignal > DEATH_GAP_MILLIS || restarted) {
            deaths++
            lastCountdown = null
        }
        if (countdown != null) lastCountdown = countdown
        inDeath = true
        lastDeathSignal = now
    }

    private fun titleText(text: String): String {
        val spaced = SPACES.replace(FORMATTING.replace(text, ""), " ")
        val ascii = buildString(spaced.length) {
            for (c in spaced) {
                val index = SMALL_CAPS.indexOf(c)
                append(if (index >= 0) 'a' + index else c)
            }
        }
        return LEADING_SYMBOLS.replace(ascii, "").trim()
    }

    private fun ownNames(): Set<String> {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return emptySet()
        val names = mutableSetOf(player.gameProfile.name)
        //? if > 1.8.9 {
        val info = mc.connection?.getPlayerInfo(player.uuid)
        val display = info?.tabListDisplayName?.string
        //?} else {
        /*val info = mc.networkHandler?.getOnlinePlayer(player.uuid)
        val display = info?.displayName?.string
        *///?}
        if (info != null) names += info.profile.name
        display?.let { FORMATTING.replace(it, "") }?.let { NAME.matchAt(it, NAME_PREFIX.find(it)?.value?.length ?: 0) }?.let { names += it.value }
        return names
    }

    private fun isOnlinePlayer(name: String): Boolean {
        val mc = Minecraft.getInstance()
        //? if > 1.8.9 {
        if (mc.connection?.getPlayerInfo(name) != null) return true
        return mc.level?.players()?.any { it.gameProfile.name.equals(name, ignoreCase = true) } == true
        //?} else {
        /*if (mc.networkHandler?.getOnlinePlayer(name) != null) return true
        return mc.world?.players?.any { it.gameProfile.name.equals(name, ignoreCase = true) } == true
        *///?}
    }
}
