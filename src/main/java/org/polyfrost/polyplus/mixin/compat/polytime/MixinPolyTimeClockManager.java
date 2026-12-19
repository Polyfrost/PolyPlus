package org.polyfrost.polyplus.mixin.compat.polytime;

//? if >= 26.1 && < 26.3 {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Map;
import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ClientClockManager.class)
public class MixinPolyTimeClockManager {
    @Shadow @Final private Map<Holder<WorldClock>, ?> clocks;

    @WrapMethod(method = "getTotalTicks")
    private long polyplus$lobbyClock(Holder<WorldClock> definition, Operation<Long> original) {
        if (!LobbyScene.terrainActive()) return original.call(definition);
        ClientClockManager.ClockInstance clock = (ClientClockManager.ClockInstance) this.clocks.get(definition);
        return clock == null ? 0L : clock.totalTicks;
    }
}
*///?}
