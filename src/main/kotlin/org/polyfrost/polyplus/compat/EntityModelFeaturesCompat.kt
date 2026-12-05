package org.polyfrost.polyplus.compat

//? if > 1.8.9 {
import net.minecraft.world.entity.Entity
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.cosmetics.access.PlayerEmotesAccess
import org.polyfrost.polyplus.client.lobby.LobbyHerobrine
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.function.Function

object EntityModelFeaturesCompat {
    private const val API_CLASS = "traben.entity_model_features.EMFAnimationApi"
    private const val STATE_CLASS = "traben.entity_model_features.models.animation.state.EMFState"
    private const val MENU_FAILURE = "Could not mark player previews as menu renders for Entity Model Features; they may copy your in-world animations"

    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/EntityModelFeaturesCompat"))
    private val menuHook = ReflectiveHook(LogManager.getLogger("PolyPlus/EntityModelFeaturesCompat"))
    private val menuFlag: Field? by lazy {
        if (!Mods.entityModelFeatures) return@lazy null
        menuHook.attempt(MENU_FAILURE, null) { Class.forName(STATE_CLASS).getField("isInGui") }
    }
    private val api: Class<*>? by lazy {
        if (!Mods.entityModelFeatures) return@lazy null
        hook.attempt("Entity Model Features has no animation API; emotes may be overridden by its animations", null) {
            Class.forName(API_CLASS)
        }
    }
    private val animatedCheck: Method? by lazy { find("isModelAnimatedByEMF", 1) }
    private val currentEntity: Method? by lazy { find("getCurrentEntity", 0) }
    private var registered = false

    @JvmStatic
    fun register() {
        if (registered || hook.broken || !Mods.entityModelFeatures) return
        registered = true
        val method = find("registerPauseCondition", 1) ?: return
        hook.attempt("Could not keep Entity Model Features animations off emoting players", Unit) {
            method.invoke(null, Function<Any?, Boolean> { holdsOwnPose(it) })
        }
    }

    @JvmStatic
    fun holdsOwnPose(entity: Any?): Boolean {
        if (entity is PlayerEmotesAccess && entity.`polyplus$emoteController`().isActive) return true
        return entity is Entity && LobbyHerobrine.shows(entity.id)
    }

    @JvmStatic
    fun animatesRoot(model: Any?): Boolean {
        if (model == null || hook.broken || !Mods.entityModelFeatures) return false
        val check = animatedCheck ?: return false
        return hook.attempt("Could not read Entity Model Features model state; capes follow the PolyPlus root pose", false) {
            check.invoke(null, model) == true && !holdsOwnPose(currentEntity?.invoke(null))
        }
    }

    fun <T> inMenu(render: () -> T): T {
        val flag = menuFlag
        if (flag == null || menuHook.broken) return render()
        val previous = menuHook.attempt(MENU_FAILURE, null) {
            flag.getBoolean(null).also { flag.setBoolean(null, true) }
        } ?: return render()
        try {
            return render()
        } finally {
            menuHook.attempt(MENU_FAILURE, Unit) { flag.setBoolean(null, previous) }
        }
    }

    private fun find(name: String, parameters: Int): Method? {
        val type = api ?: return null
        return hook.attempt("Entity Model Features has no $name; its animations may override PolyPlus poses", null) {
            Reflect.methodByArity(type, name, parameters)
        }
    }
}
//?}
