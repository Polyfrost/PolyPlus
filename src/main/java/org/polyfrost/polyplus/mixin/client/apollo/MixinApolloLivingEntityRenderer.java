package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.polyfrost.polyplus.client.apollo.ApolloNametags;
import org.spongepowered.asm.mixin.Mixin;

//? if >= 1.21.4 {
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.world.item.ItemStack;
import org.polyfrost.polyplus.server.apollo.Limb;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.UUID;
//?} else {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

//? if >= 1.21.4 && < 1.21.10
/*import net.minecraft.network.chat.Component;*/

/** Apollo entity module (flip, rainbow sheep) and armor hiding from the limb module. */
@Mixin(LivingEntityRenderer.class)
public class MixinApolloLivingEntityRenderer {
    //? if >= 1.21.4 {
    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
        at = @At("TAIL")
    )
    private void polyplus$applyApolloEffects(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
        if (ApolloNametags.drawsNametag(entity)) state.nameTag = null;
        if (!ApolloEntityEffects.getActive()) return;
        int id = entity.getId();
        UUID uuid = entity.getUUID();
        if (ApolloEntityEffects.isFlipped(id, uuid)) state.isUpsideDown = true;
        if (state instanceof HumanoidRenderState humanoid) {
            if (ApolloEntityEffects.isArmorHidden(uuid, Limb.Armor.HELMET)) humanoid.headEquipment = ItemStack.EMPTY;
            if (ApolloEntityEffects.isArmorHidden(uuid, Limb.Armor.CHESTPLATE)) humanoid.chestEquipment = ItemStack.EMPTY;
            if (ApolloEntityEffects.isArmorHidden(uuid, Limb.Armor.LEGGINGS)) humanoid.legsEquipment = ItemStack.EMPTY;
            if (ApolloEntityEffects.isArmorHidden(uuid, Limb.Armor.BOOTS)) humanoid.feetEquipment = ItemStack.EMPTY;
        }
        if (state instanceof SheepRenderState sheep && ApolloEntityEffects.isRainbowSheep(id, uuid)) {
            //? if >= 1.21.10 {
            sheep.isJebSheep = true;
            //?} else {
            /*sheep.customName = Component.literal("jeb_");*/
            //?}
        }
    }
    //?} else {
    /*@Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("RETURN"), cancellable = true)
    private void polyplus$apolloNametag(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (ApolloNametags.drawsNametag(entity)) cir.setReturnValue(false);
    }

    @Inject(method = "isEntityUpsideDown", at = @At("RETURN"), cancellable = true)
    private static void polyplus$apolloFlip(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && ApolloEntityEffects.isFlipped(entity.getId(), entity.getUUID())) cir.setReturnValue(true);
    }
    *///?}
}
//?}
