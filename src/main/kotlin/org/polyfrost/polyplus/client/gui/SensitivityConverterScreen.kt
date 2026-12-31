package org.polyfrost.polyplus.client.gui

//? if = 1.8.9 {
/*import net.minecraft.client.Options
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import org.lwjgl.input.Keyboard
import org.polyfrost.polyplus.client.features.SensitivityConverter
import java.util.concurrent.CompletableFuture

class SensitivityConverterScreen(private val parent: Screen, private val options: Options) : Screen() {
    private var pending: CompletableFuture<SensitivityConverter.PointerSettings?>? =
        CompletableFuture.supplyAsync { SensitivityConverter.windowsPointerSettings() }
    private var detected = false
    private var enhancePrecision = false

    private var sensitivityText = initialSensitivity(options.mouseSensitivity)
    private var pointerSpeedText = SensitivityConverter.DEFAULT_POINTER_SPEED.toString()

    // the widgets are created in init, which Minecraft calls before anything else on this screen
    private var sensitivity: EditBox? = null
    private var pointerSpeed: EditBox? = null
    private var apply: Button? = null
    private var converted: Double? = null

    override fun init() {
        Keyboard.enableRepeatEvents(true)
        val left = width / 2 - FIELD_WIDTH / 2
        val top = top()

        sensitivity = field(0, left, top + 12, 6, SENSITIVITY_INPUT, sensitivityText).also { it.setFocused(true) }
        pointerSpeed = field(1, left, top + 54, 2, SPEED_INPUT, pointerSpeedText)

        val applyButton = Button(APPLY_BUTTON, left, top + 110, 98, 20, "Apply")
        apply = applyButton
        buttons.clear()
        buttons.add(applyButton)
        buttons.add(Button(CANCEL_BUTTON, left + 102, top + 110, 98, 20, "Cancel"))
        update()
    }

    private fun field(id: Int, x: Int, y: Int, maxLength: Int, allowed: Regex, text: String): EditBox {
        val field = EditBox(id, font, x, y, FIELD_WIDTH, 20)
        field.setMaxLength(maxLength)
        field.setFilter { input -> allowed.matches(input.orEmpty()) }
        field.setValue(text)
        return field
    }

    private fun top(): Int = height / 2 - 62

    private fun update() {
        sensitivityText = sensitivity?.value ?: return
        pointerSpeedText = pointerSpeed?.value ?: return
        val old = sensitivityText.toDoubleOrNull()
        val speed = pointerSpeedText.toIntOrNull()
        converted = if (old != null && speed != null && old >= 0 && old <= 200 && speed >= 1 && speed <= SensitivityConverter.MAX_POINTER_SPEED) {
            SensitivityConverter.convert(old, speed)
        } else {
            null
        }
        apply?.active = converted != null
    }

    private fun apply() {
        val percent = converted ?: return
        options.mouseSensitivity = (percent / 200.0).toFloat()
        options.save()
        appliedSensitivity = options.mouseSensitivity
        appliedFrom = sensitivityText
        minecraft.setScreen(parent)
    }

    override fun removed() {
        Keyboard.enableRepeatEvents(false)
    }

    override fun tick() {
        val settings = pending?.takeIf { it.isDone }
        if (settings != null) {
            pending = null
            settings.getNow(null)?.let {
                detected = true
                enhancePrecision = it.enhancePrecision
                pointerSpeed?.setValue(it.speed.toString())
                update()
            }
        }
        sensitivity?.tick()
        pointerSpeed?.tick()
    }

    override fun keyPressed(character: Char, key: Int) {
        val sensitivity = sensitivity ?: return
        val pointerSpeed = pointerSpeed ?: return
        when (key) {
            Keyboard.KEY_ESCAPE -> minecraft.setScreen(parent)

            Keyboard.KEY_TAB -> {
                val first = sensitivity.isFocused
                sensitivity.setFocused(!first)
                pointerSpeed.setFocused(first)
            }

            Keyboard.KEY_RETURN, Keyboard.KEY_NUMPADENTER -> apply()

            else -> {
                sensitivity.keyPressed(character, key)
                pointerSpeed.keyPressed(character, key)
                update()
            }
        }
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, button: Int) {
        super.mouseClicked(mouseX, mouseY, button)
        sensitivity?.mouseClicked(mouseX, mouseY, button)
        pointerSpeed?.mouseClicked(mouseX, mouseY, button)
    }

    override fun buttonClicked(button: Button) {
        when (button.id) {
            APPLY_BUTTON -> apply()
            CANCEL_BUTTON -> minecraft.setScreen(parent)
        }
    }

    override fun render(mouseX: Int, mouseY: Int, tickDelta: Float) {
        renderBackground()
        val center = width / 2
        val left = center - FIELD_WIDTH / 2
        val top = top()

        drawCenteredString(font, "Convert Sensitivity", center, top - 34, 0xFFFFFF)
        drawCenteredString(font, "Get the raw input sensitivity that feels like your old one", center, top - 20, 0xA0A0A0)
        drawString(font, "Old sensitivity (%)", left, top, 0xA0A0A0)
        drawString(font, if (detected) "Windows mouse pointer speed (1-20, detected)" else "Windows mouse pointer speed (1-20, default 10)", left, top + 42, 0xA0A0A0)
        if (enhancePrecision) {
            drawCenteredString(font, "Enhance pointer precision is on, so the result is approximate", center, top + 136, 0xFFAA00)
        }
        sensitivity?.render()
        pointerSpeed?.render()

        val percent = converted
        if (percent == null) {
            drawCenteredString(font, "Enter a sensitivity from 0 to 200 and a speed from 1 to 20", center, top + 84, 0xFF5555)
        } else {
            drawCenteredString(font, "Raw input sensitivity: ${Math.round(percent)}%", center, top + 84, 0xFFFFFF)
            if (percent < 0 || percent > 200) {
                drawCenteredString(font, "Outside the slider's range. Applies fine, until you drag the slider.", center, top + 95, 0xA0A0A0)
            }
        }

        super.render(mouseX, mouseY, tickDelta)
    }

    private companion object {
        const val APPLY_BUTTON = 0
        const val CANCEL_BUTTON = 1
        const val FIELD_WIDTH = 200
        val SENSITIVITY_INPUT = Regex("[0-9.]*")
        val SPEED_INPUT = Regex("[0-9]*")

        var appliedSensitivity = Float.NaN
        var appliedFrom = ""

        fun initialSensitivity(current: Float): String {
            if (current == appliedSensitivity) return appliedFrom
            val percent = Math.round(current * 200.0F)
            return if (percent in 0..200) percent.toString() else ""
        }
    }
}
*///?}
