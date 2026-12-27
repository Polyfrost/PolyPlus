package org.polyfrost.polyplus.client.resourcepack

import net.minecraft.client.Minecraft
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component
//? if > 1.8.9
import net.minecraft.server.MinecraftServer
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.network.p2p.EosP2PAddress
import org.polyfrost.polyplus.client.social.SocialErrors
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

//? if fabric {
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents
import net.minecraft.server.network.config.ServerResourcePackConfigurationTask
import net.minecraft.server.network.ServerCommonPacketListenerImpl
//?}
//? if = 1.8.9 {
/*import net.minecraft.network.Connection
import net.minecraft.server.level.ServerPlayer
*///?}

object HostSharedPack {
    private val LOGGER = LogManager.getLogger("PolyPlus/SharedPack")

    @Volatile var prepared: List<SharedResourcePack.Prepared> = emptyList()
        private set

    @Volatile private var enabled = false

    fun enable() {
        enabled = true
        PolyPlusClient.SCOPE.launch {
            val result = withContext(Dispatchers.IO) { SharedResourcePack.buildFromEquipped() }
            if (!enabled) return@launch

            result
                .onSuccess { packs ->
                    prepared = packs
                    LOGGER.info("Sharing {} pack(s) with everyone who joins this world", packs.size)
                }
                .onFailure { error ->
                    prepared = emptyList()
                    SocialErrors.emit(error.message ?: "Couldn't prepare your resource packs for sharing")
                }
        }
    }

    fun disable() {
        enabled = false
        prepared = emptyList()
    }

    fun packFor(sha1: ByteArray): SharedResourcePack.Prepared? =
        prepared.firstOrNull { it.sha1.contentEquals(sha1) }

    //? if = 1.8.9 {
    /*@JvmStatic
    fun offerTo(connection: Connection, player: ServerPlayer) {
        val pack = prepared.lastOrNull() ?: return
        if (connection.address !is EosP2PAddress) return

        LOGGER.info("Offering shared resource pack '{}' to a joining P2P guest", pack.name)
        player.sendMessage(Component.translatable("polyplus.host.sharingPack", hostName()))
        player.sendResourcePack(PackHttpBridge.placeholderUrl(pack.sha1Hex), pack.sha1Hex)
    }
    *///?} else {
    private fun packInfo(pack: SharedResourcePack.Prepared, first: Boolean): MinecraftServer.ServerResourcePackInfo =
        MinecraftServer.ServerResourcePackInfo(
            UUID.nameUUIDFromBytes(pack.sha1),
            PackHttpBridge.placeholderUrl(pack.sha1Hex),
            pack.sha1Hex,
            false,
            if (first) Component.translatable("polyplus.host.sharingPacks", hostName()) else null,
        )
    //?}

    private fun hostName(): String = runCatching { Minecraft.getInstance().user.name }.getOrNull() ?: I18n.get("polyplus.host.fallbackName")

    fun registerConfigurationHook() {
        //? if fabric {
        ServerConfigurationConnectionEvents.CONFIGURE.register { handler, _ ->
            val packs = prepared
            if (packs.isEmpty()) return@register

            val connection = (handler as ServerCommonPacketListenerImpl).connection
            if (connection.remoteAddress !is EosP2PAddress) return@register

            LOGGER.info("Offering {} shared resource pack(s) to a joining P2P guest", packs.size)
            packs.forEachIndexed { index, pack ->
                handler.addTask(ServerResourcePackConfigurationTask(packInfo(pack, first = index == 0)))
            }
        }
        //?}
    }
}
