package org.polyfrost.polyplus.mixin.compat.polytime;

//? if < 26.1 && > 1.8.9 {
/*import net.minecraft.client.multiplayer.ClientLevel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.ClientLevelData.class)
public class MixinPolyTimeLevelData {
    @Shadow private long dayTime;

    @WrapMethod(method = "getDayTime")
    private long polyplus$lobbyClock(Operation<Long> original) {
        if (LobbyScene.terrainActive()) return this.dayTime;
        return original.call();
    }
}
*///?}
