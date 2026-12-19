package org.polyfrost.polyplus.mixin.client.lobby;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//? if > 1.8.9 {
import net.minecraft.client.sounds.MusicManager;
//?} else {
/*import net.minecraft.client.sound.MusicManager;
*///?}
import org.polyfrost.polyplus.client.lobby.LobbyAmbience;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(MusicManager.class)
public class MixinMusicManager {
    @WrapMethod(method = "tick")
    private void polyplus$holdForLobbyAmbience(Operation<Void> original) {
        if (LobbyAmbience.holdsMusic()) return;
        original.call();
    }
}
