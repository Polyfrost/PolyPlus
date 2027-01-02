package org.polyfrost.polyplus

import org.polyfrost.polyplus.client.PolyPlusClient

//? if fabric || ornithe {
import net.fabricmc.api.ClientModInitializer
//?}

//? if ornithe {
/*import net.minecraft.client.KeyMapping
import net.minecraft.client.Options
import net.ornithemc.osl.keybinds.api.KeybindEvents
import net.ornithemc.osl.keybinds.api.KeybindRegistry
import org.lwjgl.input.Keyboard
*///?}

//? if fabric || ornithe {
class PolyPlusEntrypoint : ClientModInitializer {
//?} else
/*class PolyPlusEntrypoint {*/

    //? if fabric || ornithe {
    override
    //?}
    fun onInitializeClient() {
        PolyPlusClient.initialize()

        //? if ornithe {
        /*KeybindEvents.REGISTER_KEYBINDS.register {
            dropModifier = KeybindRegistry.register("Drop Stack Modifier", Keyboard.KEY_NONE, "PolyPlus")
            hideScreen = KeybindRegistry.register("Hide Screen", Keyboard.KEY_F1, "PolyPlus")
            customDebug = KeybindRegistry.register("Custom F3", Keyboard.KEY_F3, "PolyPlus")
            clearShaders = KeybindRegistry.register("Clear Vanilla Shaders", Keyboard.KEY_F4, "PolyPlus")
        }
        *///?}
    }

    //? if ornithe {
    /*companion object {
        @JvmField
        var dropModifier: KeyMapping? = null

        @JvmField
        var hideScreen: KeyMapping? = null

        @JvmField
        var customDebug: KeyMapping? = null

        @JvmField
        var clearShaders: KeyMapping? = null

        @JvmStatic
        fun remap(binding: KeyMapping?, vanillaKey: Int): Int {
            if (binding == null) return vanillaKey
            val key = binding.keyCode
            return if (key > Keyboard.KEY_NONE && key < Keyboard.KEYBOARD_SIZE) key else vanillaKey
        }

        @JvmStatic
        fun isDropModifierPressed(): Boolean {
            val binding = dropModifier ?: return false
            return Options.isPressed(binding)
        }
    }
    *///?}
}
