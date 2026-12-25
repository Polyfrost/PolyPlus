package org.polyfrost.polyplus.mixin.client.lobby;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockEntityRenderDispatcher.class)
public class MixinBlockEntityRenderDispatcher {
    @WrapWithCondition(method = "render(Lnet/minecraft/world/level/block/entity/BlockEntity;FI)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/block/entity/BlockEntityRenderDispatcher;render(Lnet/minecraft/world/level/block/entity/BlockEntity;DDDFI)V"))
    private boolean polyplus$hideUnrevealed(BlockEntityRenderDispatcher dispatcher, BlockEntity blockEntity, double dx, double dy, double dz, float tickDelta, int progress) {
        return !LobbyScene.unrevealed(blockEntity.getPos().getX(), blockEntity.getPos().getZ());
    }
}
*///?}
