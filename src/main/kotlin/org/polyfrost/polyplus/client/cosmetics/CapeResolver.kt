package org.polyfrost.polyplus.client.cosmetics

import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.polyplus.client.PolyPlusCosmeticsConfig
import org.polyfrost.polyplus.client.cosmetics.access.PlayerCapeAccess
import org.polyfrost.polyplus.client.cosmetics.access.VanillaCapeLookup
import org.polyfrost.polyplus.client.cosmetics.capes.CapeCache
import org.polyfrost.polyplus.client.cosmetics.capes.CapeLook
import org.polyfrost.polyplus.client.cosmetics.capes.CapeOrder
import org.polyfrost.polyplus.client.cosmetics.capes.CapeProvider
import org.polyfrost.polyplus.client.cosmetics.capes.CapeSources
import org.polyfrost.polyplus.client.cosmetics.capes.CapeTarget
import org.polyfrost.polyplus.client.lobby.LobbyScene
import org.polyfrost.polyplus.client.network.http.responses.BodySlot
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.compat.capes.WynntilsCapes
import java.util.UUID

//? if > 1.8.9 {
import com.mojang.authlib.GameProfile
import org.polyfrost.polyplus.client.gui.preview.PreviewSkin
//?}
import net.minecraft.resources.Identifier
//? if >= 1.21.10 {
import net.minecraft.core.ClientAsset
import net.minecraft.world.entity.player.PlayerSkin
//?} elif > 1.8.9 {
/*import net.minecraft.client.resources.PlayerSkin
*///?}

object CapeResolver {
    @Volatile
    @JvmStatic
    var generation = 0
        private set

    private const val REFRESH_TICKS = 2
    private var ticks = 0

    @JvmStatic
    fun invalidate() {
        generation++
    }

    fun register() {
        eventHandler<TickEvent.End> {
            if (++ticks >= REFRESH_TICKS) {
                ticks = 0
                invalidate()
            }
        }
    }

    fun providerOf(namespace: String?): CapeProvider? = when (namespace) {
        null -> null
        "minecraft" -> CapeProvider.MOJANG
        "bettercloaks" -> CapeProvider.BETTER_CLOAKS
        else -> null
    }

    internal fun decide(target: CapeTarget, vanilla: VanillaCapeLookup, cache: CapeCache) {
        val order = CapeOrder.resolved()
        for (provider in order) {
            if (!CapeOrder.isEnabled(provider)) continue
            val source = CapeSources.of(provider) ?: continue
            if (!source.available()) continue
            val look = source.capeFor(target)
            if (look === CapeLook.None) continue
            if (look === CapeLook.Vanilla && vanilla.`polyplus$vanillaCape`() == null) continue
            cache.settle(provider.takeUnless { look === CapeLook.Bare }, look)
            return
        }
        val below = target.below?.let(CapeSources::of)
        cache.settle(null, if (below != null && below.available()) CapeLook.Bare else CapeLook.Below)
    }

    @JvmStatic
    fun hidesPolyPlusCape(player: Any): Boolean {
        if (WynntilsCapes.drawsCape(player)) return true
        val cache = (player as? PlayerCapeAccess)?.`polyplus$capeCache`() ?: return false
        return cache.resolved && cache.winner != CapeProvider.POLYPLUS
    }

    internal fun isLocal(playerId: UUID): Boolean =
        runCatching { ClientPlatform.localPlayerUuid() }.getOrNull() == playerId

    fun localShowing(): CapeProvider? {
        if (runCatching { WynntilsCapes.localCape() }.getOrNull() != null) return CapeProvider.WYNNTILS
        val worn = runCatching { localCapes() }.getOrNull()
        val rendered = worn?.winner
        val target = CapeTarget().apply {
            id = ClientPlatform.localPlayerUuid()
            name = ClientPlatform.localPlayerName()
            local = true
        }
        for (provider in CapeOrder.resolved()) {
            if (!CapeOrder.isEnabled(provider)) continue
            val source = CapeSources.of(provider)?.takeIf { it.available() } ?: continue
            val shows = when (provider) {
                CapeProvider.POLYPLUS -> localPolyPlusCape(target.id)

                CapeProvider.MOJANG -> worn?.fromAnotherMod != true && localMojangCape() ?: (rendered == provider)

                // Its answer depends on the cape your skin already has, which only the cape on you knows.
                CapeProvider.BETTER_CLOAKS -> {
                    if (worn?.look === CapeLook.Bare) return null
                    rendered == provider
                }

                else -> rendered == provider || runCatching { source.capeFor(target) }.getOrNull().let { it is CapeLook.Texture || it === CapeLook.Drawn }
            }
            if (shows) return provider
        }
        return null
    }

    fun localFromAnotherMod(): Boolean = runCatching { localCapes().fromAnotherMod }.getOrDefault(false)

    private fun localPolyPlusCape(playerId: UUID): Boolean =
        CosmeticCatalog.localEquipped().cape != null && PolyPlusCosmeticsConfig.isVisible(BodySlot.Cape, playerId)

    private fun localMojangCape(): Boolean? {
        if (MojangCapeService.isLoaded()) return MojangCapeService.activeCape() != null
        return (MojangCapeService.state as? MojangCapeState.Loaded)?.capes?.any { it.active }
    }

    //? if > 1.8.9 {
    private val previewSkins = PlayerSkinCache()
    private val accountSkins = PlayerSkinCache()
    private var previewBase: PlayerSkin? = null
    private var previewWorn: PlayerSkin? = null
    private var previewResult: PlayerSkin? = null

    private fun localCapes(): CapeCache {
        val player = Minecraft.getInstance().player?.takeUnless { LobbyScene.terrainActive() }
        if (player == null) {
            val _ = runCatching { accountSkins.cape(ClientPlatform.localPlayerUuid(), LocalAccountSkin.profile(), LocalAccountSkin.skin()) }
            return accountSkins.capes
        }
        player.skin
        return (player as PlayerCapeAccess).`polyplus$capeCache`()
    }

    fun localPreviewSkin(base: PlayerSkin): PlayerSkin {
        val player = Minecraft.getInstance().player
            ?: return previewSkins.cape(ClientPlatform.localPlayerUuid(), LocalAccountSkin.profile(), base)
        val worn = player.skin
        if (capeOf(worn) === capeOf(base) && elytraOf(worn) === elytraOf(base)) return base
        val cached = previewResult
        if (cached != null && previewBase === base && previewWorn === worn) return cached
        return rebuilt(base, capeOf(worn), elytraOf(worn)).also {
            previewBase = base
            previewWorn = worn
            previewResult = it
        }
    }

    internal fun build(original: PlayerSkin, look: CapeLook, vanilla: PlayerSkin?): PlayerSkin = when (look) {
        is CapeLook.Texture -> asset(look).let { rebuilt(original, it, if (look.elytra) it else elytraOf(original) ?: DEFAULT_ELYTRA) }
        CapeLook.Vanilla -> rebuilt(original, vanilla?.let(::capeOf), vanilla?.let(::elytraOf))
        else -> rebuilt(original, null, null)
    }

    internal fun vanillaSkin(profile: GameProfile): PlayerSkin? = runCatching {
        //? if >= 1.21.10 {
        Minecraft.getInstance().skinManager.createLookup(profile, false).get()
        //?} else {
        /*Minecraft.getInstance().skinManager.getInsecureSkin(profile)
        *///?}
    }.getOrNull()

    // A skin without an elytra texture draws the elytra from its cape, so keeping the usual look needs this one named.
    //? if >= 1.21.10 {
    private val DEFAULT_ELYTRA = Identifier.withDefaultNamespace("textures/entity/equipment/wings/elytra.png").let { ClientAsset.ResourceTexture(it, it) }

    fun capeOf(skin: PlayerSkin): ClientAsset.Texture? = skin.cape()

    fun elytraOf(skin: PlayerSkin): ClientAsset.Texture? = skin.elytra()

    internal fun bodyOf(skin: PlayerSkin): Any = skin.body()

    internal fun namespaceOf(skin: PlayerSkin): String? = skin.cape()?.texturePath()?.namespace

    private fun asset(look: CapeLook.Texture): ClientAsset.Texture =
        if (look.raw) ClientAsset.ResourceTexture(look.id, look.id) else ClientAsset.ResourceTexture(look.id)

    fun rebuilt(original: PlayerSkin, cape: ClientAsset.Texture?, elytra: ClientAsset.Texture?): PlayerSkin =
        PlayerSkin(original.body(), cape, elytra, original.model(), original.secure())
    //?} else {
    /*private val DEFAULT_ELYTRA = Identifier.withDefaultNamespace("textures/entity/elytra.png")

    fun capeOf(skin: PlayerSkin): Identifier? = skin.capeTexture()

    fun elytraOf(skin: PlayerSkin): Identifier? = skin.elytraTexture()

    internal fun bodyOf(skin: PlayerSkin): Any = skin.texture()

    internal fun namespaceOf(skin: PlayerSkin): String? = skin.capeTexture()?.namespace

    private fun asset(look: CapeLook.Texture): Identifier = look.id

    fun rebuilt(original: PlayerSkin, cape: Identifier?, elytra: Identifier?): PlayerSkin =
        PlayerSkin(original.texture(), original.textureUrl(), cape, elytra, original.model(), original.secure())
    *///?}
    //?} else {
    /*private val previewCapes = CapeCache()
    private val accountCape = VanillaCapeLookup { LocalAccountSkin.textures()?.cape }

    @JvmStatic
    fun legacyCape(look: CapeLook, original: Identifier?, vanilla: VanillaCapeLookup): Identifier? = when (look) {
        CapeLook.Below -> original
        CapeLook.Vanilla -> vanilla.`polyplus$vanillaCape`() as? Identifier
        is CapeLook.Texture -> look.id
        else -> null
    }

    private fun localCapes(): CapeCache {
        val player = Minecraft.getInstance().player?.takeUnless { LobbyScene.terrainActive() } ?: run {
            resolveAccountCape()
            return previewCapes
        }
        player.capeTextureLocation
        return (player as PlayerCapeAccess).`polyplus$capeCache`()
    }

    fun localPreviewCape(): Identifier? {
        Minecraft.getInstance().player?.let { return it.capeTextureLocation }
        return resolveAccountCape()
    }

    private fun resolveAccountCape(): Identifier? {
        val vanilla = LocalAccountSkin.textures()?.cape
        val look = previewCapes.resolve(ClientPlatform.localPlayerUuid(), LocalAccountSkin.profile().name, vanilla?.namespace, accountCape)
        return legacyCape(look, vanilla, accountCape)
    }
    *///?}
}

//? if > 1.8.9 {
class PlayerSkinCache(val capes: CapeCache = CapeCache()) : VanillaCapeLookup {
    private class Built(val look: CapeLook, val original: PlayerSkin, val body: Any, val vanilla: PlayerSkin?, val result: PlayerSkin)

    private class Entry(val caped: PlayerSkin, val skin: PreviewSkin, val result: PlayerSkin)

    private var profile: GameProfile? = null
    private var original: PlayerSkin? = null
    private var vanilla: PlayerSkin? = null
    private var built: Built? = null
    private var last: Entry? = null

    fun apply(playerId: UUID, profile: GameProfile, original: PlayerSkin): PlayerSkin {
        val caped = cape(playerId, profile, original)
        val skin = LocalSkinOverride.forPlayer(playerId)?.takeIf { MojangSkinService.isStaleLocalSkin(playerId, bodyId(original)) }
            ?: return caped
        val hit = last
        if (hit != null && hit.caped === caped && hit.skin == skin) return hit.result
        return LocalSkinOverride.withSkin(caped, skin).also { last = Entry(caped, skin, it) }
    }

    fun cape(playerId: UUID, profile: GameProfile, original: PlayerSkin): PlayerSkin {
        this.profile = profile
        this.original = original
        val look = capes.resolve(playerId, profile.name, CapeResolver.namespaceOf(original), this)
        if (look === CapeLook.Below) return original
        val hit = built
        if (hit != null && hit.look == look && hit.vanilla === vanilla && sameBase(hit, original)) return hit.result
        val source = vanilla
        return CapeResolver.build(original, look, source).also {
            built = Built(look, original, CapeResolver.bodyOf(original), source, it)
        }
    }

    override fun `polyplus$vanillaCape`(): Any? {
        val original = original ?: return null
        if (CapeResolver.capeOf(original) == null) return null
        val profile = profile ?: return null
        return CapeResolver.vanillaSkin(profile).also { vanilla = it }?.let(CapeResolver::capeOf)
    }

    private fun sameBase(hit: Built, original: PlayerSkin): Boolean =
        hit.original === original ||
            hit.body == CapeResolver.bodyOf(original) && hit.original.model() == original.model() && hit.original.secure() == original.secure()

    private fun bodyId(skin: PlayerSkin): String =
        //? if >= 1.21.10 {
        skin.body().texturePath().toString()
        //?} else {
        /*skin.texture().toString()
        *///?}
}
//?}
