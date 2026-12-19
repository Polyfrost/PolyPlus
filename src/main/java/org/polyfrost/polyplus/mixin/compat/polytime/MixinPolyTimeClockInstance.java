package org.polyfrost.polyplus.mixin.compat.polytime;

//? if >= 26.3 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import net.minecraft.client.ClientClockManager;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientClockManager.ClientClockInstance.class)
public class MixinPolyTimeClockInstance {
    @Shadow
    private long totalTicks;

    @WrapMethod(method = "totalTicks")
    private long polyplus$lobbyClock(Operation<Long> original) {
        if (LobbyScene.terrainActive()) return this.totalTicks;
        return original.call();
    }
}
//?}
