package org.polyfrost.polyplus.mixin.client.access;

// 26.4 builds the disconnect button as a DraftIconButton without keeping it in a field
//? if > 1.8.9 && < 26.4-alpha {
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PauseScreen.class)
public interface PauseScreenAccessor {
    @Accessor("disconnectButton")
    Button polyplus$disconnectButton();
}
//?}
