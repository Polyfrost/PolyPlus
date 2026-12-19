package org.polyfrost.polyplus.mixin.compat.bobby;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.api.lobby.LobbyApi;
import org.polyfrost.polyplus.client.gui.preview.PlayerPreviewRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "de.johni0702.minecraft.bobby.Bobby", remap = false)
public class MixinBobby {
    @WrapMethod(method = "isEnabled", remap = false, require = 0, expect = 0)
    private boolean polyplus$skipSceneLevels(Operation<Boolean> original) {
        boolean building = LobbyApi.isBuilding() || PlayerPreviewRenderer.isBuildingLevel();
        if (building) return false;
        return original.call();
    }
}
//?}
