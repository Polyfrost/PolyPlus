package org.polyfrost.polyplus.mixin.client.lobby;

//? if >= 1.21.8 && < 26.2 {
/*import net.minecraft.client.gui.components.DebugScreenOverlay;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugScreenOverlay.class)
public class MixinDebugScreenOverlay {
    @WrapMethod(method = "render3dCrosshair")
    private void polyplus$hideLobbyCrosshair(Operation<Void> original) {
        if (LobbyScene.terrainActive()) return;
        original.call();
    }
}
*///?}
