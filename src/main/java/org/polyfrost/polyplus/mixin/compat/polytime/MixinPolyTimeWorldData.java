package org.polyfrost.polyplus.mixin.compat.polytime;

//? if = 1.8.9 {
/*import net.minecraft.world.level.storage.LevelData;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelData.class)
public class MixinPolyTimeWorldData {
    @Shadow private long timeOfDay;

    @WrapMethod(method = "getTimeOfDay")
    private long polyplus$lobbyClock(Operation<Long> original) {
        if (LobbyScene.terrainActive()) return this.timeOfDay;
        return original.call();
    }
}
*///?}
