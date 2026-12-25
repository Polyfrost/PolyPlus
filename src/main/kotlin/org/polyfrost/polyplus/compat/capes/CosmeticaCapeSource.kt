package org.polyfrost.polyplus.compat.capes

import kotlinx.coroutines.suspendCancellableCoroutine
import net.minecraft.resources.Identifier
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.cosmetics.CapeResolver
import org.polyfrost.polyplus.client.cosmetics.capes.CapeLook
import org.polyfrost.polyplus.client.cosmetics.capes.CapeOrder
import org.polyfrost.polyplus.client.cosmetics.capes.CapeProvider
import org.polyfrost.polyplus.client.cosmetics.capes.CapeTarget
import org.polyfrost.polyplus.client.cosmetics.capes.CapeTier
import org.polyfrost.polyplus.client.cosmetics.capes.ManagedCapeSource
import org.polyfrost.polyplus.client.cosmetics.capes.OwnedCape
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.compat.Mods
import org.polyfrost.polyplus.compat.Reflect
import org.polyfrost.polyplus.compat.ReflectiveHook
import java.lang.reflect.Field
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.util.Optional
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import java.util.function.Consumer
import java.util.function.Function
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.LivingEntity
//?}

internal object CosmeticaCapeSource : ManagedCapeSource {
    private val logger = LogManager.getLogger("PolyPlus/CosmeticaCapes")
    private val hook = ReflectiveHook(logger)

    private const val REFRESH_MS = 60_000L
    private const val NO_OUTFIT = "Wear an outfit in Cosmetica first, then pick a cape."
    private const val SIGNED_OUT = "Sign in to Cosmetica to change your cape."
    private const val CHANGE_FAILED = "Couldn't change your Cosmetica cape. Try again in a moment."

    override val provider = CapeProvider.COSMETICA
    override val tier = CapeTier.MANAGE
    override val editUrl = "https://cosmetica.cc/explore"

    private class Cape(val id: String, val name: String, val texture: Identifier?)

    private class Access(
        val authenticated: Method,
        val outfits: Method,
        val requestAsync: Method,
        val selfCosmetics: Method,
        val entityCosmetics: Method?,
        val cloak: Method,
        val outfitId: Method,
        val image: Method,
        val capeId: Method,
        val capeName: Method,
        val external: Method,
        val location: Field,
        val fromApi: Method,
        val ownOutfits: Method,
        val modify: Method,
        val dto: Class<*>,
        val setCloak: Method,
        val outfitCloak: Method,
        val updateOwn: Method,
    )

    @Volatile
    private var capes: List<Cape>? = null

    @Volatile
    private var loadedAt = 0L

    @Volatile
    var loading = false
        private set

    @Volatile
    var failed = false
        private set

    private val access: Access? by lazy {
        if (!Mods.loaded("cosmetica")) return@lazy null
        hook.attempt("Cosmetica changed, so PolyPlus can't place its capes in your cape order", null) {
            val api = load("cc.cosmetica.core.api.CosmeticaAPI")
            val cosmetics = load("cc.cosmetica.core.api.Cosmetics")
            val imageCosmetic = load("cc.cosmetica.core.api.ImageCosmetic")
            val outfitsApi = load("gg.cloaks.javaclient.api.OutfitsApi")
            val outfit = load("gg.cloaks.javaclient.model.Outfit")
            val dto = load("gg.cloaks.javaclient.model.CreateOutfitDto")
            val textureCosmetic = load("gg.cloaks.javaclient.model.AnimatedTextureCosmetic")
            Access(
                authenticated = api.getMethod("isAuthenticated"),
                outfits = api.getMethod("outfits"),
                requestAsync = load("cc.cosmetica.core.api.AsyncApi").getMethod("requestAsync", Function::class.java),
                selfCosmetics = load("cc.cosmetica.core.builtin.manager.SelfCosmeticManager").getMethod("getCosmetics"),
                entityCosmetics = entityLookup(cosmetics),
                cloak = cosmetics.getMethod("getCloak"),
                outfitId = cosmetics.getMethod("getOutfitId"),
                image = imageCosmetic.getMethod("getImage"),
                capeId = imageCosmetic.getMethod("getId"),
                capeName = imageCosmetic.getMethod("getName"),
                external = imageCosmetic.getMethod("isExternal"),
                location = load("cc.cosmetica.core.api.CachedImage").getField("location"),
                fromApi = imageCosmetic.getMethod("fromAPI", textureCosmetic),
                ownOutfits = outfitsApi.getMethod("getOwn"),
                modify = outfitsApi.getMethod("modify", String::class.java, dto),
                dto = dto,
                setCloak = dto.getMethod("setCloak", String::class.java),
                outfitCloak = outfit.getMethod("getCloak"),
                updateOwn = load("cc.cosmetica.cosmetica.Cosmetica").getMethod("updateOwnCosmetics", outfit),
            ).also { api.getMethod("addAuthenticationChangeCallback", Consumer::class.java).invoke(null, Consumer<Any?> { onAuthChanged() }) }
        }
    }

    override fun available(): Boolean = access != null && !hook.broken

    fun signedIn(): Boolean {
        val access = access ?: return false
        if (hook.broken) return false
        return hook.attempt("Could not ask Cosmetica if you're signed in", false) { access.authenticated.invoke(null) as Boolean }
    }

    override fun capeFor(target: CapeTarget): CapeLook {
        if (target.below == provider) return CapeLook.Below
        val access = access ?: return CapeLook.None
        if (hook.broken) return CapeLook.None
        return hook.attempt("Could not read a Cosmetica cape", CapeLook.None) {
            val cosmetics = cosmeticsOf(access, target) ?: return CapeLook.None
            val cloak = (access.cloak.invoke(cosmetics) as Optional<*>).orElse(null) ?: return CapeLook.None
            textureOf(access, cloak)?.let { CapeLook.Texture(it, raw = true) } ?: CapeLook.None
        }
    }

    override fun owned(): List<OwnedCape> {
        val access = access ?: return emptyList()
        if (!signedIn()) return emptyList()
        val worn = wornCape(access)
        val listed = capes.orEmpty().filter { it.id != worn?.id }
        return listOfNotNull(worn).plus(listed).map { OwnedCape(provider, it.id, it.name, it.id == worn?.id, it.texture) }
    }

    fun loaded(): Boolean = capes != null

    fun refreshIfStale() {
        val access = access ?: return
        if (loading || !signedIn()) return
        if (capes != null && System.currentTimeMillis() - loadedAt < REFRESH_MS) return
        loading = true
        val future = runCatching { request(access) { api -> access.ownOutfits.invoke(api) } }
            .getOrElse { CompletableFuture<Any?>().apply { completeExceptionally(it) } }
        future.whenComplete { outfits, error ->
            ClientPlatform.runOnMain {
                if (error != null || outfits !is List<*>) {
                    logger.warn("Could not load your Cosmetica outfits", unwrap(error))
                    failed = true
                } else {
                    capes = outfits.mapNotNull { outfit -> runCatching { capeOf(access, outfit) }.getOrNull() }.distinctBy { it.id }
                    failed = false
                }
                loadedAt = System.currentTimeMillis()
                loading = false
                CapeOrder.changed()
            }
        }
    }

    override suspend fun equip(id: String): Result<Unit> = setCloak(id)

    override suspend fun unequip(): Result<Unit> = setCloak(null)

    private suspend fun setCloak(id: String?): Result<Unit> {
        val access = access ?: return Result.failure(IllegalStateException(SIGNED_OUT))
        if (!signedIn()) return Result.failure(IllegalStateException(SIGNED_OUT))
        val outfitId = ownCosmetics(access)?.let { (access.outfitId.invoke(it) as Optional<*>).orElse(null) as? String }
            ?: return Result.failure(IllegalStateException(NO_OUTFIT))
        val outfit = runCatching {
            val dto = access.dto.getConstructor().newInstance().also { access.setCloak.invoke(it, id) }
            awaitFuture(request(access) { api -> access.modify.invoke(api, outfitId, dto) })
        }.getOrElse {
            logger.warn("Could not change your Cosmetica cape", unwrap(it))
            return Result.failure(IllegalStateException(CHANGE_FAILED, it))
        }
        ClientPlatform.runOnMain {
            runCatching { access.updateOwn.invoke(null, outfit) }.onFailure { logger.warn("Could not refresh your Cosmetica cape", unwrap(it)) }
            CapeResolver.invalidate()
            CapeOrder.changed()
        }
        return Result.success(Unit)
    }

    // Cosmetica's requestAsync returns a CompletableFuture of the call's result
    @Suppress("UNCHECKED_CAST")
    private fun request(access: Access, call: (Any) -> Any?): CompletableFuture<Any?> {
        val api = access.outfits.invoke(null)
        return access.requestAsync.invoke(api, Function<Any?, Any?> { call(requireNotNull(it)) }) as CompletableFuture<Any?>
    }

    private suspend fun awaitFuture(future: CompletableFuture<Any?>): Any? = suspendCancellableCoroutine { cont ->
        future.whenComplete { value, error -> if (error != null) cont.resumeWithException(error) else cont.resume(value) }
    }

    private fun onAuthChanged() {
        ClientPlatform.runOnMain {
            capes = null
            loadedAt = 0L
            failed = false
            CapeResolver.invalidate()
            CapeOrder.changed()
        }
    }

    private fun cosmeticsOf(access: Access, target: CapeTarget): Any? {
        val found = entityCosmetics(access, target.id)
        if (found != null) return found
        return if (target.local) ownCosmetics(access) else null
    }

    private fun ownCosmetics(access: Access): Any? = (access.selfCosmetics.invoke(null) as Optional<*>).orElse(null)

    private fun wornCape(access: Access): Cape? = hook.attempt("Could not read your Cosmetica cape", null) {
        val cosmetics = ownCosmetics(access) ?: return null
        val cloak = (access.cloak.invoke(cosmetics) as Optional<*>).orElse(null) ?: return null
        if (access.external.invoke(cloak) as Boolean) return null
        Cape(access.capeId.invoke(cloak) as String, access.capeName.invoke(cloak) as String, textureOf(access, cloak))
    }

    private fun capeOf(access: Access, outfit: Any?): Cape? {
        val cloak = access.outfitCloak.invoke(outfit) ?: return null
        val image = access.fromApi.invoke(null, cloak) ?: return null
        return Cape(access.capeId.invoke(image) as String, access.capeName.invoke(image) as String, textureOf(access, image))
    }

    private fun textureOf(access: Access, cloak: Any): Identifier? = access.location.get(access.image.invoke(cloak)) as? Identifier

    private fun unwrap(error: Throwable?): Throwable? {
        var current = error
        while (current != null && (current is CompletionException || current is InvocationTargetException)) current = current.cause ?: break
        return current
    }

    private fun load(name: String): Class<*> = Reflect.find(name) ?: error("Cosmetica has no $name")

    private fun entityLookup(cosmetics: Class<*>): Method? =
        //? if > 1.8.9 {
        cosmetics.getMethod("getCosmetics", LivingEntity::class.java)
        //?} else {
        /*null
        *///?}

    private fun entityCosmetics(access: Access, id: UUID): Any? {
        //? if > 1.8.9 {
        val lookup = access.entityCosmetics ?: return null
        val player = Minecraft.getInstance().level?.getPlayerByUUID(id) ?: return null
        return (lookup.invoke(null, player) as Optional<*>).orElse(null)
        //?} else {
        /*return null
        *///?}
    }
}
