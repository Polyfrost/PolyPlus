package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.world.entity.LivingEntity;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.polyfrost.polyplus.client.apollo.ApolloNametags;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.polyfrost.polyplus.client.apollo.ApolloStaffMods;
import org.polyfrost.polyplus.server.apollo.Nametag;
import org.polyfrost.polyplus.server.apollo.StaffMod;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 1.8.9: Apollo nametags (PolyPlus draws them, the server's render distance applies), the entity module's flip and the
// glow module's outline colour, on the living-entity renderer.
@Mixin(LivingEntityRenderer.class)
public class MixinApolloLegacyLivingRenderer {
    @Shadow
    protected boolean renderMarker;

    @Unique
    private static @Nullable LivingEntity polyplus$solidEntity;

    @WrapMethod(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z")
    private boolean polyplus$inline$apolloNametag(LivingEntity entity, Operation<Boolean> original) {
        boolean staffDraws = entity instanceof Player && ApolloStaffMods.isEnabled(StaffMod.Mod.NAMETAGS);
        return !staffDraws && !ApolloNametags.isHidden(entity.getUuid()) && original.call(entity);
    }

    // a SHOWN override forces the tag past the scoreboard team rule, like on Lunar; entities are matched by identity
    @SuppressWarnings("ReferenceEquality")
    @ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("RETURN"))
    private boolean polyplus$forceApolloNametag(boolean shown, LivingEntity entity) {
        if (shown) return true;
        Nametag.Override override = ApolloNametags.INSTANCE.override(entity.getUuid());
        if (override == null || override.getVisibility() != Nametag.Visibility.SHOWN) return false;
        Minecraft mc = Minecraft.getInstance();
        return Minecraft.renderNames() && mc.player != null && entity != mc.player && !entity.isInvisibleTo(mc.player);
    }

    @ModifyExpressionValue(method = "renderNameTag(Lnet/minecraft/world/entity/LivingEntity;DDD)V", at = @At(value = "CONSTANT", args = "floatValue=64.0"))
    private float polyplus$apolloNametagDistance(float distance) {
        return (float) ApolloServerRules.nametagDistance(distance);
    }

    @ModifyExpressionValue(method = "renderNameTag(Lnet/minecraft/world/entity/LivingEntity;DDD)V", at = @At(value = "CONSTANT", args = "floatValue=32.0"))
    private float polyplus$apolloSneakingNametagDistance(float distance) {
        return Math.min(distance, (float) ApolloServerRules.nametagDistance(distance));
    }

    @Inject(method = "applyRotation(Lnet/minecraft/world/entity/LivingEntity;FFF)V", at = @At("TAIL"))
    private void polyplus$apolloFlip(LivingEntity entity, float age, float bodyYaw, float tickDelta, CallbackInfo ci) {
        if (!ApolloEntityEffects.isFlipped(entity.getId(), entity.getUuid())) return;
        GlStateManager.translatef(0.0F, entity.height + 0.1F, 0.0F);
        GlStateManager.rotatef(180.0F, 0.0F, 0.0F, 1.0F);
    }

    // The outline pass shows an invisible entity the server made glow, like the glowing effect on newer versions
    @ModifyExpressionValue(method = "renderModel(Lnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isInvisible()Z"))
    private boolean polyplus$apolloGlowInvisible(boolean invisible, LivingEntity entity) {
        return invisible && !(renderMarker && ApolloEntityEffects.glowColor(entity.getUuid()) != null);
    }

    @Inject(method = "setupSolidState(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"))
    private void polyplus$apolloGlowEntity(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        polyplus$solidEntity = entity;
    }

    @WrapOperation(method = "setupSolidState(Lnet/minecraft/world/entity/LivingEntity;)Z",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/GlStateManager;color4f(FFFF)V"))
    private void polyplus$apolloGlowColor(float red, float green, float blue, float alpha, Operation<Void> original) {
        LivingEntity entity = polyplus$solidEntity;
        polyplus$solidEntity = null;
        Integer glow = entity == null ? null : ApolloEntityEffects.glowColor(entity.getUuid());
        if (glow == null || glow == ApolloEntityEffects.TEAM_COLOR) {
            original.call(red, green, blue, alpha);
        } else {
            GlStateManager.color4f((glow >> 16 & 0xFF) / 255.0F, (glow >> 8 & 0xFF) / 255.0F, (glow & 0xFF) / 255.0F, alpha);
        }
    }
}
*///?}
