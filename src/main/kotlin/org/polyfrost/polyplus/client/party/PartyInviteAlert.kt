package org.polyfrost.polyplus.client.party

import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.SimpleSoundInstance

//? if > 1.8.9 {
import net.minecraft.sounds.SoundEvents
//?} else {
/*import net.minecraft.resource.Identifier
*///?}

enum class PartyInviteAlert(val popup: Boolean, val sound: Boolean) {
    POPUP(popup = true, sound = false),
    SOUND(popup = false, sound = true),
    POPUP_AND_SOUND(popup = true, sound = true);

    companion object {
        private const val PITCH = 1.2f
        private const val VOLUME = 0.8f

        fun playSound() {
            //? if > 1.8.9 {
            //~ if >= 26.4 'NOTE_BLOCK_PLING.value()' -> 'NOTE_BLOCK_PLING'
            val sound = SoundEvents.NOTE_BLOCK_PLING.value()
            Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(sound, PITCH, VOLUME))
            //?} else {
            /*val sound = Identifier("note.pling")
            Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(sound, PITCH, VOLUME))
            *///?}
        }
    }
}
