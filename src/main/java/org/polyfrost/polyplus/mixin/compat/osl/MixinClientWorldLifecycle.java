package org.polyfrost.polyplus.mixin.compat.osl;

//? if = 1.8.9 {
/*import com.bawnorton.mixinsquared.TargetHandler;
import net.minecraft.client.multiplayer.ClientLevel;
import org.polyfrost.polyplus.api.lobby.LobbyApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientLevel.class, priority = 1500)
public class MixinClientWorldLifecycle {
    @TargetHandler(mixin = "net.ornithemc.osl.lifecycle.impl.mixin.client.ClientWorldMixin", name = "osl$lifecycle$startTick")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$noLobbyTickStart(CallbackInfo ci) {
        if (LobbyApi.isLobbyLevel((ClientLevel) (Object) this)) ci.cancel();
    }

    @TargetHandler(mixin = "net.ornithemc.osl.lifecycle.impl.mixin.client.ClientWorldMixin", name = "osl$lifecycle$endTick")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$noLobbyTickEnd(CallbackInfo ci) {
        if (LobbyApi.isLobbyLevel((ClientLevel) (Object) this)) ci.cancel();
    }
}
*///?}
