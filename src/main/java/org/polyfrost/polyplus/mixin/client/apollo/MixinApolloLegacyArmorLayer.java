package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.render.entity.layer.AbstractArmorLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.polyfrost.polyplus.server.apollo.Limb;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

// 1.8.9: the Apollo limb module's armour hiding. 1.8.9 numbers armour slots 4 (helmet) down to 1 (boots).
@Mixin(AbstractArmorLayer.class)
public class MixinApolloLegacyArmorLayer {
    @WrapOperation(method = "renderArmor", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/entity/layer/AbstractArmorLayer;getArmor(Lnet/minecraft/world/entity/LivingEntity;I)Lnet/minecraft/world/item/ItemStack;"))
    private @Nullable ItemStack polyplus$apolloHideArmor(AbstractArmorLayer<?> layer, LivingEntity entity, int slot, Operation<ItemStack> original) {
        Limb.Armor piece = switch (slot) {
            case 4 -> Limb.Armor.HELMET;
            case 3 -> Limb.Armor.CHESTPLATE;
            case 2 -> Limb.Armor.LEGGINGS;
            case 1 -> Limb.Armor.BOOTS;
            default -> null;
        };
        if (piece != null && ApolloEntityEffects.isArmorHidden(entity.getUuid(), piece)) return null;
        return original.call(layer, entity, slot);
    }
}
*///?}
