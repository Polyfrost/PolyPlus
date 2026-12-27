package org.polyfrost.polyplus.mixin.compat.fabric;

//? if > 1.8.9 {
import com.bawnorton.mixinsquared.TargetHandler;
import net.minecraft.world.entity.Entity;
import org.polyfrost.polyplus.api.lobby.LobbyApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.multiplayer.ClientLevel$EntityCallbacks", priority = 1500)
public class MixinEntityCallbacksLifecycle {
    //? if >= 26.1 {
    @TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.ClientLevelEntityCallbacksMixin", name = "invokeLoadEntity")
    //?} else {
    /*@TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.ClientWorldClientEntityHandlerMixin", name = "invokeLoadEntity")
    *///?}
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$noLobbyEntityLoad(Entity entity, CallbackInfo original, CallbackInfo ci) {
        if (LobbyApi.isLobbyLevel(entity.level())) ci.cancel();
    }

    //? if >= 26.1 {
    @TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.ClientLevelEntityCallbacksMixin", name = "invokeUnloadEntity")
    //?} else {
    /*@TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.ClientWorldClientEntityHandlerMixin", name = "invokeUnloadEntity")
    *///?}
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$noLobbyEntityUnload(Entity entity, CallbackInfo original, CallbackInfo ci) {
        if (LobbyApi.isLobbyLevel(entity.level())) ci.cancel();
    }
}
//?}
