package org.polyfrost.polyplus.mixin.compat.fabric;

//? if > 1.8.9 {
import com.bawnorton.mixinsquared.TargetHandler;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import org.polyfrost.polyplus.api.lobby.LobbyApi;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientChunkCache.class, priority = 1500)
public class MixinClientChunkCacheLifecycle {
    @Shadow
    @Final
    private ClientLevel level;

    //? if >= 1.21.11 {
    @TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.ClientChunkCacheMixin", name = "onChunkLoad")
    //?} else {
    /*@TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.ClientChunkManagerMixin", name = "onChunkLoad")
    *///?}
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$noLobbyChunkLoad(CallbackInfo ci) {
        if (LobbyApi.isLobbyLevel(level)) ci.cancel();
    }
}
//?}
