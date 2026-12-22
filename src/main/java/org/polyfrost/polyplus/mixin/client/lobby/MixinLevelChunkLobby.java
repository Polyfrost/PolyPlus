package org.polyfrost.polyplus.mixin.client.lobby;

//? if >= 26.1 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.polyfrost.polyplus.client.lobby.LobbyRegistries;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Final;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class MixinLevelChunkLobby {
    @Shadow
    @Final
    Level level;

    @WrapMethod(method = "createBlockEntity")
    private @Nullable BlockEntity polyplus$noLobbyBlockEntitiesUnbound(BlockPos pos, Operation<BlockEntity> original) {
        if (!LobbyRegistries.componentsBound() && LobbyScene.INSTANCE.isSceneLevel(this.level)) return null;
        return original.call(pos);
    }
}
//?}
