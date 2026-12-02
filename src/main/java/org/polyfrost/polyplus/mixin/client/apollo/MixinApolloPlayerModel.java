package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.model.geom.ModelPart;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.polyfrost.polyplus.server.apollo.Limb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

//? if >= 1.21.11 {
import net.minecraft.client.model.player.PlayerModel;
//?} else {
/*import net.minecraft.client.model.PlayerModel;*/
//?}

//? if >= 1.21.10 {
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
//?} elif >= 1.21.4 {
/*import net.minecraft.client.renderer.entity.state.PlayerRenderState;
*///?} else {
/*import net.minecraft.world.entity.LivingEntity;
*///?}

//? if >= 1.21.4
import org.polyfrost.polyplus.client.apollo.ApolloRenderStateAccess;

/**
 * Apollo limb module: hides the body parts the server picked. Player models are shared by every player, so a part
 * this mixin hid is shown again for the next player that has nothing hidden.
 */
@Mixin(PlayerModel.class)
public class MixinApolloPlayerModel {
    @Unique
    private boolean polyplus$apolloHidParts;

    //? if >= 1.21.10 {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("RETURN"))
    private void polyplus$apolloHideParts(AvatarRenderState state, CallbackInfo ci) {
        polyplus$apply(((ApolloRenderStateAccess) state).polyplus$apolloUuid());
    }
    //?} elif >= 1.21.4 {
    /*@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;)V", at = @At("RETURN"))
    private void polyplus$apolloHideParts(PlayerRenderState state, CallbackInfo ci) {
        polyplus$apply(((ApolloRenderStateAccess) state).polyplus$apolloUuid());
    }
    *///?} else {
    /*@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("RETURN"))
    private void polyplus$apolloHideParts(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float yRot, float xRot, CallbackInfo ci) {
        polyplus$apply(entity.getUUID());
    }
    *///?}

    @Unique
    private void polyplus$apply(UUID uuid) {
        boolean hide = ApolloEntityEffects.hasHiddenBodyParts(uuid);
        if (!hide && !polyplus$apolloHidParts) return;
        PlayerModel model = (PlayerModel) (Object) this;
        polyplus$part(uuid, Limb.Body.HEAD, model.head, model.hat);
        polyplus$part(uuid, Limb.Body.TORSO, model.body, model.jacket);
        polyplus$part(uuid, Limb.Body.LEFT_ARM, model.leftArm, model.leftSleeve);
        polyplus$part(uuid, Limb.Body.RIGHT_ARM, model.rightArm, model.rightSleeve);
        polyplus$part(uuid, Limb.Body.LEFT_LEG, model.leftLeg, model.leftPants);
        polyplus$part(uuid, Limb.Body.RIGHT_LEG, model.rightLeg, model.rightPants);
        polyplus$apolloHidParts = hide;
    }

    @Unique
    private void polyplus$part(UUID uuid, Limb.Body part, ModelPart base, ModelPart overlay) {
        if (ApolloEntityEffects.isBodyPartHidden(uuid, part)) {
            base.visible = false;
            overlay.visible = false;
        } else if (polyplus$apolloHidParts) {
            // the overlay's visibility follows the player's skin settings, which vanilla sets again each frame
            base.visible = true;
        }
    }
}
//?}
