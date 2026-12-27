package org.polyfrost.polyplus.client.gui.pausescreen

//? if > 1.8.9 {
import net.minecraft.locale.Language
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.network.chat.contents.TranslatableFormatException
import java.util.Optional
//?}

// resolves widget text the way it reads without server resource packs or a pack's own glyphs; the vanilla pause screen
// still shows the pack's version, since only it draws with the pack's fonts
internal object PauseText {
    private val FORMATTING = Regex("§.?")

    fun plain(text: String): String = text.replace(FORMATTING, "")

    @JvmStatic
    fun hasPackGlyphs(text: String): Boolean = text.codePoints().anyMatch(::isPackGlyph)

    private fun withoutPackGlyphs(text: String): String =
        if (hasPackGlyphs(text)) buildString { text.codePoints().filter { !isPackGlyph(it) }.forEach(::appendCodePoint) }.trim() else text

    private fun isPackGlyph(codePoint: Int): Boolean = when (Character.getType(codePoint).toByte()) {
        Character.PRIVATE_USE, Character.UNASSIGNED -> true
        else -> false
    }

    //? if > 1.8.9 {
    fun of(component: Component): String = withoutPackGlyphs(plain(buildString { flatten(component, this) }))

    private fun flatten(component: Component, out: StringBuilder) {
        when (val contents = component.contents) {
            is TranslatableContents -> out.append(translate(contents))

            //~ if >= 26.4 'contents.visit(' -> 'contents.visitUnbounded('
            else -> contents.visitUnbounded(FormattedText.ContentConsumer<Unit> { text ->
                out.append(text)
                Optional.empty()
            })
        }
        component.siblings.forEach { flatten(it, out) }
    }

    private fun translate(contents: TranslatableContents): String {
        val template = (Language.getInstance() as? ClientTranslationsAccess)?.`polyplus$clientTranslation`(contents.key)
            ?: return MutableComponent.create(contents).string
        val args = contents.args.map { if (it is Component) Component.literal(of(it)) else it }.toTypedArray()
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
    /*fun of(text: String, vanilla: String?): String {
        val plain = plain(text)
        return if (vanilla != null && hasPackGlyphs(plain)) vanilla else withoutPackGlyphs(plain)
    }
    *///?}
}
