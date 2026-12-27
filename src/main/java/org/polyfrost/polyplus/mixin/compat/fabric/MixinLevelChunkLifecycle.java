package org.polyfrost.polyplus.mixin.compat.fabric;

//? if > 1.8.9 {
import com.bawnorton.mixinsquared.TargetHandler;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.polyfrost.polyplus.api.lobby.LobbyApi;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LevelChunk.class, priority = 1500)
public class MixinLevelChunkLifecycle {
    @Shadow
    @Final
    private Level level;

    //? if >= 1.21.11 {
    @TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.LevelChunkMixin", name = "onLoadBlockEntity")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$noLobbyBlockEntityLoad(Object replaced, BlockEntity blockEntity, CallbackInfoReturnable<Object> cir) {
        if (LobbyApi.isLobbyLevel(level)) cir.setReturnValue(replaced);
    }
    //?} else {
    /*@TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.WorldChunkMixin", name = "onLoadBlockEntity")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$noLobbyBlockEntityLoad(CallbackInfo ci) {
        if (LobbyApi.isLobbyLevel(level)) ci.cancel();
    }
    *///?}

    //? if >= 26.1 {
    @TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.LevelChunkMixin", name = "onRemoveBlockEntity(Lnet/minecraft/world/level/block/entity/BlockEntity;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V")
    //?} else if >= 1.21.11 {
    /*@TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.LevelChunkMixin", name = "onRemoveBlockEntity(Lnet/minecraft/class_2586;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V")
    *///?} else {
    /*@TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.WorldChunkMixin", name = "onRemoveBlockEntity(Lnet/minecraft/class_2586;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V")
    *///?}
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$noLobbyBlockEntityReplace(CallbackInfo ci) {
        if (LobbyApi.isLobbyLevel(level)) ci.cancel();
    }

    //? if >= 26.1 {
    @TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.LevelChunkMixin", name = "onRemoveBlockEntity(Lnet/minecraft/core/BlockPos;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V")
    //?} else if >= 1.21.11 {
    /*@TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.LevelChunkMixin", name = "onRemoveBlockEntity(Lnet/minecraft/class_2338;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V")
    *///?} else {
    /*@TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.WorldChunkMixin", name = "onRemoveBlockEntity(Lnet/minecraft/class_2338;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;Lnet/minecraft/class_2586;)V")
    *///?}
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$noLobbyBlockEntityUnload(CallbackInfo ci) {
        if (LobbyApi.isLobbyLevel(level)) ci.cancel();
    }
}
//?}
