package org.polyfrost.polyplus.mixin.client.lobby;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.Level;
import org.polyfrost.polyplus.client.lobby.LobbyLights;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.polyfrost.polyplus.client.lobby.LobbySky;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
public class MixinWorld {
    @ModifyReturnValue(method = "getSkyColor", at = @At("RETURN"))
    private Vec3 polyplus$lobbySkyColor(Vec3 color) {
        return LobbyScene.terrainActive() ? LobbySky.skyColor(color) : color;
    }

    @ModifyExpressionValue(method = "findLight", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getLight()I"))
    private int polyplus$switchedOffLobbyLight(int original, BlockPos pos, LightLayer type) {
        return LobbyLights.emission(this, pos.toLong(), original);
    }
}
*///?}
