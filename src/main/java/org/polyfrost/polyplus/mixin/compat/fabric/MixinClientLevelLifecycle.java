package org.polyfrost.polyplus.mixin.compat.fabric;

//? if >= 26.1 {
import com.bawnorton.mixinsquared.TargetHandler;
import net.minecraft.client.multiplayer.ClientLevel;
import org.polyfrost.polyplus.api.lobby.LobbyApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientLevel.class, priority = 1500)
public class MixinClientLevelLifecycle {
    @TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.ClientLevelMixin", name = "endLevelTick")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$noLobbyTick(CallbackInfo ci) {
        if (LobbyApi.isLobbyLevel((ClientLevel) (Object) this)) ci.cancel();
    }
}
//?}
