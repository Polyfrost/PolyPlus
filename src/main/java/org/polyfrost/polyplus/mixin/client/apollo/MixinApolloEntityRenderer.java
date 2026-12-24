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
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

//? if >= 26.1 {
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
//?}
//? if >= 1.21.10 {
import net.minecraft.world.entity.EntityAttachment;
import java.util.List;
//?}
import net.minecraft.network.chat.Component;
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
        //? if >= 1.21.10 {
        polyplus$applyApolloNametag(entity, state, partialTick);
        //?} else {
        /*if (ApolloNametags.drawsNametag(entity)) state.nameTag = null;
        *///?}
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
    //? if >= 1.21.10 {

    @Unique
    private static void polyplus$applyApolloNametag(Entity entity, EntityRenderState state, float partialTick) {
        boolean vanilla = state.nameTag != null;
        if (!ApolloNametags.showsName(entity, vanilla, state.distanceToCameraSq)) {
            state.nameTag = null;
            //? if >= 26.1 {
            if (ApolloNametags.isHidden(entity.getUUID())) state.scoreText = null;
            //?} else {
            /*if (state instanceof AvatarRenderState avatar && ApolloNametags.isHidden(entity.getUUID())) avatar.scoreText = null;
            *///?}
            return;
        }
        List<Component> lines = ApolloNametags.lines(entity.getUUID());
        if (!vanilla) {
            state.nameTagAttachment = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getYRot(partialTick));
            if (state.nameTagAttachment == null) return;
            state.nameTag = entity.getDisplayName();
        }
        // the bottom line takes the name's place; the ones above it are stacked on at submit time
        if (!lines.isEmpty()) state.nameTag = lines.get(lines.size() - 1);
    }
    //?}
    //? if >= 26.1 {

    @Inject(
        method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;I)V",
        at = @At("TAIL")
    )
    private void polyplus$submitApolloLines(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, int offset, CallbackInfo ci) {
        if (state.nameTag == null || state.nameTagAttachment == null) return;
        List<Component> lines = ApolloNametags.lines(((ApolloRenderStateAccess) state).polyplus$apolloUuid());
        if (lines.size() < 2) return;
        // same spacing vanilla puts between the below-name score and the name
        float step = 9.0F * 1.15F * EntityRenderer.NAMETAG_SCALE;
        poseStack.pushPose();
        poseStack.translate(0.0F, state.scoreText != null ? step * 2 : step, 0.0F);
        for (int i = lines.size() - 2; i >= 0; i--) {
            //? if >= 26.2 {
            collector.submitNameTag(poseStack, state.nameTagAttachment, offset, lines.get(i), !state.isDiscrete, state.lightCoords, camera);
            //?} else {
            /*collector.submitNameTag(poseStack, state.nameTagAttachment, offset, lines.get(i), !state.isDiscrete, state.lightCoords, state.distanceToCameraSq, camera);
            *///?}
            poseStack.translate(0.0F, step, 0.0F);
        }
        poseStack.popPose();
    }
    //?}
}
//?}
