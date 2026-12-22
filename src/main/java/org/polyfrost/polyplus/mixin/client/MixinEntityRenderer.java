package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.polyfrost.polyplus.client.PolyPlusBadge;
//? if >= 1.21.4
import org.polyfrost.polyplus.client.emotes.duo.MarkerGhost;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >= 1.21.4 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
//?}

//? if = 1.21.1 {
/*import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
*///?}

@Mixin(EntityRenderer.class)
public class MixinEntityRenderer {
    //? if >= 1.21.4 {
    @ModifyReturnValue(method = "getNameTag", at = @At("RETURN"))
    private @Nullable Component polyplus$badgeNameTag(@Nullable Component original, Entity entity) {
        if (MarkerGhost.isGhost(entity)) return null;
        if (original != null && entity instanceof AbstractClientPlayer player) {
            return PolyPlusBadge.decorate(original, player.getUUID());
        }
        return original;
    }
    //?} else {
    /*@ModifyVariable(method = "renderNameTag", at = @At("HEAD"), argsOnly = true)
    private Component polyplus$badgeNameTag(Component displayName, @Local(argsOnly = true, ordinal = 0) Entity entity) {
        if (displayName != null && entity instanceof AbstractClientPlayer player) {
            return PolyPlusBadge.decorate(displayName, player.getUUID());
        }
        return displayName;
    }
    *///?}
}
//?} else {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.polyfrost.polyplus.client.PolyPlusBadge;
import org.polyfrost.polyplus.client.emotes.duo.MarkerGhost;
import org.polyfrost.polyplus.client.gui.pausescreen.PauseAvatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(LivingEntityRenderer.class)
public class MixinEntityRenderer {
    @WrapMethod(method = "renderNameTag(Lnet/minecraft/world/entity/LivingEntity;DDD)V")
    private void polyplus$hidePauseAvatarName(LivingEntity entity, double x, double y, double z, Operation<Void> original) {
        if (PauseAvatar.hidesName(entity) || MarkerGhost.isGhost(entity)) return;
        original.call(entity, x, y, z);
    }

    @ModifyExpressionValue(method = "renderNameTag(Lnet/minecraft/world/entity/LivingEntity;DDD)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/Component;getFormattedString()Ljava/lang/String;"))
    private String polyplus$badgeNameTag(String name, LivingEntity entity) {
        return entity instanceof AbstractClientPlayer player ? PolyPlusBadge.decorate(name, player.getUuid()) : name;
    }
}
*///?}
