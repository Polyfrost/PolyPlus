package org.polyfrost.polyplus.compat

//? if > 1.8.9 {
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents
//?} else {
/*import net.minecraft.text.LiteralText
import net.minecraft.network.chat.Component as Text
import net.minecraft.network.chat.contents.TranslatableContents as TranslatableText
*///?}
import org.apache.logging.log4j.LogManager
import java.lang.reflect.Field

object E4mcCompat {
    private const val DOMAIN_KEY = "text.e4mc_minecraft.domainAssigned"
    private const val LIVE_STATE = "STARTED"

    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/e4mc"))

    private val sessionField: Field? by lazy { Reflect.find("link.e4mc.E4mcClient")?.let { Reflect.field(it, "session") } }

    private val stateField: Field? by lazy { Reflect.find("link.e4mc.QuiclimeSession")?.let { Reflect.field(it, "state") } }

    class Link(val address: String, val hidden: Boolean)

    private class Capture(val session: Any, val link: Link)

    @Volatile
    private var captured: Capture? = null

    val link: Link?
        get() {
            val capture = captured ?: return null
            val session = currentSession() ?: return null
            return capture.link.takeIf { session === capture.session && stateOf(session) == LIVE_STATE }
        }

    private fun currentSession(): Any? {
        val field = sessionField ?: return null
        return hook.attempt("Couldn't read the e4mc session", null) { field.get(null) }
    }

    private fun stateOf(session: Any): String? {
        val field = stateField ?: return null
        return hook.attempt("Couldn't read the e4mc session state", null) { (field.get(session) as? Enum<*>)?.name }
    }

    private fun capture(link: Link?) {
        if (link == null || hook.broken) return
        val session = currentSession() ?: return
        captured = Capture(session, link)
    }

    private fun usable(address: String?): String? = address?.trim()?.takeIf { it.isNotEmpty() && it.none(Char::isWhitespace) }

    //? if > 1.8.9 {
    @JvmStatic
    fun observe(message: Component) {
        if (sessionField == null) return
        val contents = message.contents as? TranslatableContents ?: return
        if (contents.key != DOMAIN_KEY) return
        val shown = contents.args.firstOrNull() as? Component ?: return
        val hidden = shown.contents is TranslatableContents
        val address = usable(copied(shown) ?: shown.string.takeUnless { hidden })
        capture(address?.let { Link(it, hidden) })
    }

    //? if >= 1.21.5 {
    private fun copied(text: Component): String? = (text.style.clickEvent as? ClickEvent.CopyToClipboard)?.value()
    //?} else {
    /*private fun copied(text: Component): String? =
        text.style.clickEvent?.takeIf { it.action == ClickEvent.Action.COPY_TO_CLIPBOARD }?.value
    *///?}
    //?} else {
    /*@JvmStatic
    fun observe(message: Text) {
        if (sessionField == null) return
        val translatable = message as? TranslatableText ?: return
        if (translatable.key != DOMAIN_KEY) return
        val address = usable((translatable.args.firstOrNull() as? LiteralText)?.rawString)
        capture(address?.let { Link(it, false) })
    }
    *///?}
}
