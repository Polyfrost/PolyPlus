package org.polyfrost.polyplus.mixin.client.lobby;

//? if = 1.8.9 {
/*import net.minecraft.client.render.world.WorldRenderer;
import org.polyfrost.polyplus.client.lobby.LobbyLegacyRender;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.polyfrost.polyplus.client.lobby.LobbySodiumWave;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldRenderer.class)
public class MixinWorldRenderer {
    @Inject(method = "render(Lnet/minecraft/client/render/block/BlockLayer;DILnet/minecraft/entity/Entity;)I", at = @At("HEAD"))
    private void polyplus$bindLobbyTerrain(CallbackInfoReturnable<Integer> cir) {
        if (LobbyScene.terrainActive()) LobbyLegacyRender.bindTerrain();
    }

    @Inject(method = "render(Lnet/minecraft/client/render/block/BlockLayer;DILnet/minecraft/entity/Entity;)I", at = @At("RETURN"))
    private void polyplus$unbindLobbyTerrain(CallbackInfoReturnable<Integer> cir) {
        if (!LobbyScene.terrainActive()) return;
        LobbyLegacyRender.unbindTerrain();
        LobbySodiumWave.check();
    }
}
*///?}
