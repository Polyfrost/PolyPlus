package org.polyfrost.polyplus.mixin.client.lobby;

//? if < 26.1 && > 1.8.9 {
/*import net.minecraft.client.DeltaTracker;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DeltaTracker.Timer.class)
public class MixinDeltaTrackerTimer {
    @WrapMethod(method = "getGameTimeDeltaPartialTick")
    private float polyplus$drivenPartial(boolean runsNormally, Operation<Float> original) {
        Float partial = LobbyScene.framePartial();
        if (partial != null) return partial;
        return original.call(runsNormally);
    }
}
*///?}
