package org.polyfrost.polyplus.client.launcher

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
//? if > 1.8.9 {
import com.mojang.authlib.minecraft.UserApiService
//? if >= 26.3 {
import com.mojang.authlib.services.FriendsService
import com.mojang.authlib.services.MinecraftServicesDiscoveryService
//? if >= 26.4
import net.minecraft.SharedConstants
import com.mojang.authlib.services.ProfileResult
//?} else {
/*import com.mojang.authlib.yggdrasil.ProfileResult
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService
*///?}
//? if = 26.2 {
/*import com.mojang.authlib.yggdrasil.FriendsService
*///?}
import net.minecraft.client.Minecraft
import net.minecraft.client.User
//? if >= 26.2 {
import net.minecraft.client.gui.screens.social.PlayerSocialManager
import net.minecraft.client.gui.screens.social.RemoteFriendListUpdateHandler
//?}
import net.minecraft.client.multiplayer.ProfileKeyPairManager
import net.minecraft.client.multiplayer.chat.report.AbuseReportSender
import net.minecraft.client.telemetry.ClientTelemetryManager
import net.minecraft.client.multiplayer.chat.report.ReportingContext
import java.util.Optional
//?} else {
/*import com.mojang.authlib.GameProfile
import com.mojang.util.UUIDTypeAdapter
import net.minecraft.client.Minecraft
import net.minecraft.client.Session
*///?}
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.cosmetics.LocalAccountSkin
import org.polyfrost.polyplus.client.cosmetics.MojangSkinService
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyRealms
import org.polyfrost.polyplus.client.utils.ClientPlatform
//? if > 1.8.9
import org.polyfrost.polyplus.compat.AccountSwitchCompat
import java.util.UUID
import java.util.concurrent.CompletableFuture

//? if >= 26.3 {
private typealias AuthService = MinecraftServicesDiscoveryService
//?} elif > 1.8.9 {
/*private typealias AuthService = YggdrasilAuthenticationService
*///?}

object AccountSwitch {
    private val LOGGER = LogManager.getLogger("PolyPlus/Accounts")

    var revision by mutableIntStateOf(0)
        private set

    fun apply(account: LauncherAccountStore.StoredAccount): Boolean = runCatching {
        val newId = LauncherAccountStore.parseUuid(account.id) ?: error("bad account id ${account.id}")
        val microsoft = account.kind.equals("microsoft", ignoreCase = true)
        //? if > 1.8.9 {
        val profile = fetchProfile(newId)
        val auth = authService()
        val userApiService = createUserApiService(auth, account.accessToken, microsoft)
        val userProperties = fetchUserProperties(userApiService)
        //? if >= 26.2
        val friendsService = createFriendsService(auth, account.accessToken)

        val switched = ClientPlatform.runOnMainSync {
            val mc = Minecraft.getInstance()
            val user = mc.user
            val previousId = user.profileId
            mutateUser(user, account.username, newId, account.accessToken)
            if (previousId != newId) user.xuid = Optional.empty()
            //? if < 1.21.10 {
            /*user.type = if (microsoft) User.Type.MSA else User.Type.LEGACY
            *///?}

            val accessor = mc
            accessor.user = user
            accessor.profileFuture = CompletableFuture.completedFuture(profile)
            accessor.userApiService = userApiService
            accessor.userPropertiesFuture = CompletableFuture.completedFuture(userProperties)
            accessor.profileKeyPairManager = keyPairManager(mc, user, userApiService, microsoft)
            mc.playerSocialManager.service = userApiService
            val reporting = mc.reportingContext as Any as ReportingContext
            reporting.sender = AbuseReportSender.create(reporting.environment, userApiService)
            if (previousId != newId && mc.level == null) replaceTelemetry(mc, user, userApiService)
            //? if >= 26.2 {
            if (friendsService != null && (previousId == newId || mc.level == null)) {
                // its updates go to whichever list is current
                //? if >= 26.4
                mc.signalingClient?.close()
                if (previousId == newId) renewFriends(mc, friendsService, userProperties) else replaceFriends(mc, friendsService, userApiService)
                //? if >= 26.4
                auth?.let { replaceSignaling(mc, it, account.accessToken) }
            }
            //?}
            LocalAccountSkin.onAccountSwitched(newId, profile?.profile())
            AccountSwitchCompat.notifySwitch(user.profileId, user.name, user.accessToken)
            previousId != newId
        }
        //?} else {
        /*val profile = fetchProfile(GameProfile(newId, account.username))
        val switched = ClientPlatform.runOnMainSync {
            val mc = Minecraft.getInstance()
            val previousId = mc.session.profile.id
            mc.session = Session(account.username, UUIDTypeAdapter.fromUUID(newId), account.accessToken, if (microsoft) "mojang" else "legacy")
            mc.profileProperties.apply {
                clear()
                profile?.let { putAll(it.properties) }
            }
            LocalAccountSkin.onAccountSwitched(newId, profile)
            previousId != newId
        }
        *///?}
        if (switched) {
            MojangSkinService.clearLocalOverride()
            PolyPlusClient.refresh()
        }
        LobbyRealms.onAccountSwitched()
        Snapshot.withMutableSnapshot { revision++ }
        true
    }.getOrElse {
        LOGGER.error("Failed to switch account in-session", it)
        false
    }

    //? if > 1.8.9 {
    private fun mutateUser(user: User, name: String, uuid: UUID, accessToken: String) {
        val accessor = user
        accessor.name = name
        accessor.uuid = uuid
        accessor.accessToken = accessToken
    }

    private fun authService(): AuthService? = runCatching {
        //? if >= 26.3 {
        //~ if >= 26.4 'true)' -> 'true, SharedConstants.getCurrentVersion().id())'
        MinecraftServicesDiscoveryService.create(Minecraft.getInstance().proxy, true, SharedConstants.getCurrentVersion().id())
        //?} else {
        /*YggdrasilAuthenticationService(Minecraft.getInstance().proxy)
        *///?}
    }.onFailure {
        LOGGER.warn("Could not reach the Minecraft services for the switched account", it)
    }.getOrNull()

    private fun createUserApiService(auth: AuthService?, accessToken: String, microsoft: Boolean): UserApiService {
        if (!microsoft || auth == null) return UserApiService.OFFLINE
        return runCatching {
            auth.createUserApiService(accessToken)
        }.onFailure {
            LOGGER.warn("Could not create the user API service for the switched account", it)
        }.getOrDefault(UserApiService.OFFLINE)
    }

    private fun fetchUserProperties(service: UserApiService): UserApiService.UserProperties = runCatching {
        service.fetchProperties()
    }.onFailure {
        LOGGER.warn("Could not fetch the user properties for the switched account", it)
    }.getOrDefault(UserApiService.OFFLINE_PROPERTIES)

    private fun replaceTelemetry(mc: Minecraft, user: User, userApiService: UserApiService) {
        val previous = mc.telemetryManager
        mc.telemetryManager = ClientTelemetryManager(mc, userApiService, user)
        previous.close()
    }

    //? if >= 26.2 {
    private fun createFriendsService(auth: AuthService?, accessToken: String): FriendsService? = runCatching {
        auth?.createFriendsService(accessToken)
    }.onFailure {
        LOGGER.warn("Could not create the friends service for the switched account", it)
    }.getOrNull()

    private fun replaceFriends(mc: Minecraft, friendsService: FriendsService, userApiService: UserApiService) {
        val accessor = mc
        val previous = accessor.remoteFriendListUpdateHandler
        //? if >= 26.3
        mc.playerSocialManager.presenceHandler.sendOfflinePresence()
        previous.close()
        val handler = RemoteFriendListUpdateHandler(friendsService, mc)
        val social = PlayerSocialManager(mc, userApiService, friendsService, handler)
        accessor.remoteFriendListUpdateHandler = handler
        accessor.playerSocialManager = social
        if (social.isFriendListEnabled) handler.start()
    }

    // new objects would forget muted players, and blocked ones while a server is being joined
    private fun renewFriends(mc: Minecraft, friendsService: FriendsService, userProperties: UserApiService.UserProperties) {
        mc.playerSocialManager.friendsService = friendsService
        mc.playerSocialManager.presenceHandler.friendsService = friendsService
        mc.remoteFriendListUpdateHandler.friendsService = friendsService
        // does nothing if the list is off, as turning it on updates it too
        val _ = mc.remoteFriendListUpdateHandler.forceUpdate()
        // launching with an expired session turns both off
        if (userProperties !== UserApiService.OFFLINE_PROPERTIES) {
            mc.playerSocialManager.setFriendListEnabled(mc.friendsEnabled())
            mc.playerSocialManager.setAllowFriendRequests(mc.allowFriendRequests())
        }
    }
    //?}

    //? if >= 26.4 {
    private fun replaceSignaling(mc: Minecraft, auth: AuthService, accessToken: String) {
        if (mc.signalingClient == null) return
        val signaling = auth.createSignalingService(accessToken)
        signaling.addPresenceListener(mc.playerSocialManager.presenceHandler::updatePresenceWith)
        signaling.addFriendsListener { mc.remoteFriendListUpdateHandler.applyFriendUpdate(it.updateType(), it.friendDto()) }
        mc.signalingClient = signaling
        signaling.start()
    }
    //?}

    private fun keyPairManager(
        mc: Minecraft,
        user: User,
        userApiService: UserApiService,
        microsoft: Boolean,
    ): ProfileKeyPairManager = if (microsoft) {
        ProfileKeyPairManager.create(userApiService, user, mc.gameDirectory.toPath())
    } else {
        ProfileKeyPairManager.EMPTY_KEY_MANAGER
    }

    private fun fetchProfile(id: UUID): ProfileResult? = runCatching {
        Minecraft.getInstance().//? if >= 1.21.10 {
            services().sessionService()
    //?} else {
    /*minecraftSessionService
    *///?}
            .fetchProfile(id, true)
    }.onFailure {
        LOGGER.warn("Could not fetch the game profile for {}", id, it)
    }.getOrNull()
    //?} else {
    /*private fun fetchProfile(profile: GameProfile): GameProfile? = runCatching {
        Minecraft.getInstance().sessionService.fillProfileProperties(profile, true)
    }.onFailure {
        LOGGER.warn("Could not fetch the game profile for {}", profile.id, it)
    }.getOrNull()
    *///?}
}
