package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.21.1 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.layers.SheepFurLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.animal.Sheep;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 1.21.1 reads the jeb_ name straight from the sheep while rendering its wool.
@Mixin(SheepFurLayer.class)
public class MixinApolloLegacyLayers {
    @WrapOperation(
        method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/animal/Sheep;FFFFFF)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Sheep;hasCustomName()Z")
    )
    private boolean polyplus$apolloRainbowName(Sheep sheep, Operation<Boolean> original) {
        return ApolloEntityEffects.isRainbowSheep(sheep.getId(), sheep.getUUID()) || original.call(sheep);
    }

    @WrapOperation(
        method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/animal/Sheep;FFFFFF)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Sheep;getName()Lnet/minecraft/network/chat/Component;")
    )
    private Component polyplus$apolloRainbow(Sheep sheep, Operation<Component> original) {
        return ApolloEntityEffects.isRainbowSheep(sheep.getId(), sheep.getUUID()) ? Component.literal("jeb_") : original.call(sheep);
    }
}
*///?}
