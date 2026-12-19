package org.polyfrost.polyplus.mixin.client.nameplate.render;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.polyfrost.polyplus.client.nameplate.render.LegacyNameTagDeferral;
import org.polyfrost.polyplus.client.nameplate.render.NameTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public class MixinNameTagSneak {
    @WrapOperation(
        method = "renderNameTag(Lnet/minecraft/world/entity/LivingEntity;DDD)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;shouldRenderNameTag(Lnet/minecraft/world/entity/LivingEntity;)Z")
    )
    private boolean polyplus$deferNameTag(
        LivingEntityRenderer<?> renderer,
        LivingEntity entity,
        Operation<Boolean> original,
        LivingEntity unusedEntity,
        double x,
        double y,
        double z
    ) {
        return original.call(renderer, entity) && !LegacyNameTagDeferral.defer(renderer, entity, x, y, z);
    }

    @Inject(
        method = "renderNameTag(Lnet/minecraft/world/entity/LivingEntity;DDD)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/vertex/Tesselator;getInstance()Lnet/minecraft/client/render/vertex/Tesselator;")
    )
    private void polyplus$beginSneakingNameTag(LivingEntity entity, double x, double y, double z, CallbackInfo ci) {
        NameTags.beginSneaking(entity);
    }

    @ModifyArg(
        method = "renderNameTag(Lnet/minecraft/world/entity/LivingEntity;DDD)V",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/GlStateManager;rotatef(FFFF)V", ordinal = 1),
        index = 0
    )
    private float polyplus$faceCamera(float pitch) {
        return NameTags.cameraPitch(pitch);
    }

    @ModifyArg(
        method = "renderNameTag(Lnet/minecraft/world/entity/LivingEntity;DDD)V",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/BufferBuilder;color(FFFF)Lcom/mojang/blaze3d/vertex/BufferBuilder;"),
        index = 3
    )
    private float polyplus$hideSneakingBackground(float alpha) {
        return NameTags.backgroundAlpha(alpha);
    }

    @WrapOperation(
        method = "renderNameTag(Lnet/minecraft/world/entity/LivingEntity;DDD)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;draw(Ljava/lang/String;III)I")
    )
    private int polyplus$drawSneakingNameText(Font font, String text, int x, int y, int color, Operation<Integer> original) {
        return NameTags.drawName(font, text, x, y, color, original);
    }
}
*///?}
