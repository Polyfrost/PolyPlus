package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.render.entity.PlayerRenderer;
import net.minecraft.client.render.model.ModelPart;
import net.minecraft.client.render.model.entity.PlayerModel;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.polyfrost.polyplus.server.apollo.Limb;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

// 1.8.9: the Apollo limb module's body-part hiding. The player renderer sets every part visible (skin options aside)
// before each player is drawn, so parts hidden here come back for the next player.
@Mixin(PlayerRenderer.class)
public class MixinApolloLegacyPlayerParts {
    @Inject(method = "setModelStatus", at = @At("TAIL"))
    private void polyplus$apolloHideParts(AbstractClientPlayer player, CallbackInfo ci) {
        UUID uuid = player.getUuid();
        if (!ApolloEntityEffects.hasHiddenBodyParts(uuid)) return;
        PlayerModel model = ((PlayerRenderer) (Object) this).getModel();
        polyplus$hide(uuid, Limb.Body.HEAD, model.head, model.hat);
        polyplus$hide(uuid, Limb.Body.TORSO, model.body, model.jacket);
        polyplus$hide(uuid, Limb.Body.LEFT_ARM, model.leftArm, model.leftSleeve);
        polyplus$hide(uuid, Limb.Body.RIGHT_ARM, model.rightArm, model.rightSleeve);
        polyplus$hide(uuid, Limb.Body.LEFT_LEG, model.leftLeg, model.leftPants);
        polyplus$hide(uuid, Limb.Body.RIGHT_LEG, model.rightLeg, model.rightPants);
    }

    @Unique
    private static void polyplus$hide(UUID uuid, Limb.Body part, ModelPart inner, ModelPart outer) {
        if (!ApolloEntityEffects.isBodyPartHidden(uuid, part)) return;
        inner.visible = false;
        outer.visible = false;
    }
}
*///?}
