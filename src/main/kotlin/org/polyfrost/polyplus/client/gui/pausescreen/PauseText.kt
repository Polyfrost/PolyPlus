package org.polyfrost.polyplus.client.gui.pausescreen

//? if > 1.8.9 {
import net.minecraft.locale.Language
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.network.chat.contents.TranslatableFormatException
import java.util.Optional
//?} else {
/*import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Component as Text
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.network.chat.contents.TranslatableContents as TranslatableText
import java.util.IllegalFormatException
import java.util.Locale
*///?}

// resolves text the way it reads without a pack's own glyphs, and for the pause menu also without server resource packs;
// the vanilla screens still show the pack's version, since only they draw with the pack's fonts
internal object PauseText {
    private val FORMATTING = Regex("§.?")

    fun plain(text: String): String = text.replace(FORMATTING, "")

    @JvmStatic
    fun hasPackGlyphs(text: String): Boolean = text.codePoints().anyMatch(::isPackGlyph)

    fun withoutPackGlyphs(text: String): String {
        if (!hasPackGlyphs(text)) return text
        val kept = buildString { text.codePoints().filter { !isPackGlyph(it) }.forEach(::appendCodePoint) }.trim()
        return if (plain(kept).isBlank()) "" else kept
    }

    fun worldName(name: String, folder: String): String =
        if (hasPackGlyphs(name)) withoutPackGlyphs(name).ifEmpty { withoutPackGlyphs(folder) }.ifEmpty { "World" } else name

    private fun isPackGlyph(codePoint: Int): Boolean = when (Character.getType(codePoint).toByte()) {
        Character.PRIVATE_USE, Character.UNASSIGNED -> true
        else -> false
    }

    //? if > 1.8.9 {
    fun translate(key: String, vararg args: Any): String = of(Component.translatable(key, *args))

    fun of(component: Component): String = withoutPackGlyphs(resolve(component, serverText = true))

    fun withoutServerPacks(component: Component): String = withoutPackGlyphs(resolve(component, serverText = false))

    private fun resolve(component: Component, serverText: Boolean): String =
        buildString { flatten(component, serverText, this) }

    private fun flatten(component: Component, serverText: Boolean, out: StringBuilder) {
        when (val contents = component.contents) {
            is TranslatableContents -> out.append(translate(contents, serverText))

            //~ if >= 26.4 'contents.visit(' -> 'contents.visitUnbounded('
            else -> contents.visitUnbounded(FormattedText.ContentConsumer<Unit> { text ->
                out.append(text)
                Optional.empty()
            })
        }
        component.siblings.forEach { flatten(it, serverText, out) }
    }

    private fun translate(contents: TranslatableContents, serverText: Boolean): String {
        val language = Language.getInstance()
        val client = (language as? ClientTranslationsAccess)?.`polyplus$clientTranslation`(contents.key)
            ?: return MutableComponent.create(contents).string
        val template = if (serverText) language.getOrDefault(contents.key).takeUnless(::hasPackGlyphs) ?: client else client
        val args = contents.args.map { if (it is Component) Component.literal(resolve(it, serverText)) else it }.toTypedArray()
        val out = StringBuilder()
        return try {
            TranslatableContents(contents.key, contents.fallback, args)
                //~ if >= 26.4 'it.string' -> 'it.getString(Int.MAX_VALUE)'
                .decomposeTemplate(template) { out.append(it.getString(Int.MAX_VALUE)) }
            out.toString()
        } catch (_: TranslatableFormatException) {
            template
        }
    }
    //?} else {
    /*fun translate(key: String, vararg args: Any): String = of(I18n.get(key, *args), key, *args)

    fun of(component: Text): String = withoutPackGlyphs(buildString { flatten(component, this) })

    private fun flatten(component: Text, out: StringBuilder) {
        val text = component.content
        out.append(
            when (component) {
                is TranslatableText -> resolve(text, component.key, component.args.map { if (it is Text) of(it) else it }.toTypedArray())
                is Component -> resolve(text, (component.contents as? TranslatableContents)?.key, emptyArray())
                else -> text
            },
        )
        component.siblings.forEach { flatten(it, out) }
    }

    fun of(text: String, key: String?, vararg args: Any?): String = withoutPackGlyphs(resolve(text, key, args))

    private fun resolve(text: String, key: String?, args: Array<out Any?>): String {
        if (key == null || !hasPackGlyphs(text)) return text
        return I18n.locale?.`polyplus$clientTranslation`(key)?.let { format(it, args) } ?: text
    }

    private fun format(template: String, args: Array<out Any?>): String? = try {
        String.format(Locale.getDefault(), template, *args)
    } catch (_: IllegalFormatException) {
        null
    }
    *///?}
}
