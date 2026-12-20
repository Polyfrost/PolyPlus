package org.polyfrost.polyplus.mixin.client.apollo;

//? if >= 1.21.4 {
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.polyfrost.polyplus.client.apollo.ApolloNametags;
import org.polyfrost.polyplus.client.apollo.ApolloRenderStateAccess;
import org.polyfrost.polyplus.server.apollo.Limb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

//? if < 1.21.10
/*import net.minecraft.network.chat.Component;*/
//? if >= 1.21.10 && < 26.1
/*import net.minecraft.client.renderer.entity.state.AvatarRenderState;*/

/** Tags each render state with its entity and applies the Apollo nametag, armor and rainbow sheep overrides to it. */
@Mixin(EntityRenderer.class)
public class MixinApolloEntityRenderer {
    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V",
        at = @At("TAIL")
    )
    private void polyplus$tagApolloEntity(Entity entity, EntityRenderState state, float partialTick, CallbackInfo ci) {
        ((ApolloRenderStateAccess) state).polyplus$setApolloEntity(entity.getId(), entity.getUUID());
    }

    // subclasses fill in equipment, wool and score text after their super call, so this waits for the finished state
    @Inject(
        method = "createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;",
        at = @At("RETURN")
    )
    private void polyplus$applyApolloEffects(Entity entity, float partialTick, CallbackInfoReturnable<EntityRenderState> cir) {
        EntityRenderState state = cir.getReturnValue();
        if (ApolloNametags.drawsNametag(entity)) {
            state.nameTag = null;
            //? if >= 26.1 {
            if (ApolloNametags.isHidden(entity.getUUID())) state.scoreText = null;
            //?} elif >= 1.21.10 {
            /*if (state instanceof AvatarRenderState avatar && ApolloNametags.isHidden(entity.getUUID())) avatar.scoreText = null;
            *///?}
        }
        if (!ApolloEntityEffects.getActive()) return;
        UUID uuid = entity.getUUID();
        if (state instanceof HumanoidRenderState humanoid) {
            if (ApolloEntityEffects.isArmorHidden(uuid, Limb.Armor.HELMET)) humanoid.headEquipment = ItemStack.EMPTY;
            if (ApolloEntityEffects.isArmorHidden(uuid, Limb.Armor.CHESTPLATE)) humanoid.chestEquipment = ItemStack.EMPTY;
            if (ApolloEntityEffects.isArmorHidden(uuid, Limb.Armor.LEGGINGS)) humanoid.legsEquipment = ItemStack.EMPTY;
            if (ApolloEntityEffects.isArmorHidden(uuid, Limb.Armor.BOOTS)) humanoid.feetEquipment = ItemStack.EMPTY;
        }
        if (state instanceof SheepRenderState sheep && ApolloEntityEffects.isRainbowSheep(entity.getId(), uuid)) {
            //? if >= 1.21.10 {
            sheep.isJebSheep = true;
            //?} else {
            /*sheep.customName = Component.literal("jeb_");*/
            //?}
        }
    }
}
//?}
