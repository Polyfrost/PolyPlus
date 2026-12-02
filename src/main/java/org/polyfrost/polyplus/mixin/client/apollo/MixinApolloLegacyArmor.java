package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.21.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.polyfrost.polyplus.server.apollo.Limb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.1 renders armor straight from the entity, so hidden pieces are skipped here.
@Mixin(HumanoidArmorLayer.class)
public class MixinApolloLegacyArmor {
    @Inject(method = "renderArmorPiece", at = @At("HEAD"), cancellable = true)
    private void polyplus$apolloHideArmor(PoseStack poseStack, MultiBufferSource buffers, LivingEntity entity, EquipmentSlot slot, int light, HumanoidModel<?> model, CallbackInfo ci) {
        Limb.Armor piece = switch (slot) {
            case HEAD -> Limb.Armor.HELMET;
            case CHEST -> Limb.Armor.CHESTPLATE;
            case LEGS -> Limb.Armor.LEGGINGS;
            case FEET -> Limb.Armor.BOOTS;
            default -> null;
        };
        if (piece != null && ApolloEntityEffects.isArmorHidden(entity.getUUID(), piece)) ci.cancel();
    }
}
*///?}
