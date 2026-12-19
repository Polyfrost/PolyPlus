package org.polyfrost.polyplus.mixin.client.lobby;

//? if >= 1.21.8 && < 26.2 {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
//? if >= 26.1 {
/^import net.minecraft.client.renderer.state.level.CameraRenderState;
^///?} else {
/^import net.minecraft.client.Camera;
^///?}

@Mixin(DebugScreenOverlay.class)
public class MixinDebugScreenOverlay {
    @WrapMethod(method = "render3dCrosshair")
    //? if >= 26.1 {
    /^private void polyplus$inline$hideLobbyCrosshair(CameraRenderState camera, int guiScale, Operation<Void> original) {
        if (!LobbyScene.terrainActive()) original.call(camera, guiScale);
    }
    ^///?} else {
    /^private void polyplus$inline$hideLobbyCrosshair(Camera camera, Operation<Void> original) {
        if (!LobbyScene.terrainActive()) original.call(camera);
    }
    ^///?}
}
*///?}
