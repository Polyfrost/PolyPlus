package org.polyfrost.polyplus.mixin.client.lobby;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.BlockLightEngine;
import org.polyfrost.polyplus.client.lobby.LobbyLights;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockLightEngine.class)
public abstract class MixinBlockLightEngineLobby {
    @ModifyReturnValue(method = "getEmission", at = @At("RETURN"))
    private int polyplus$switchedOffLobbyLight(int original, long pos, BlockState state) {
        return LobbyLights.emission(this, pos, original);
    }
}
//?}
