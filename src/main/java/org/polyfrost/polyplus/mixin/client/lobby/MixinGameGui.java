package org.polyfrost.polyplus.mixin.client.lobby;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import org.polyfrost.polyplus.client.gui.pausescreen.PauseStage;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Gui.class)
public class MixinGameGui {
    @WrapMethod(method = "render")
    private void polyplus$inline$hideLobbyHud(float tickDelta, Operation<Void> original) {
        if (LobbyScene.terrainActive() || PauseStage.hidesHud()) {
            Minecraft.getInstance().gameRenderer.setupGuiState();
            return;
        }
        original.call(tickDelta);
    }
}
*///?}
