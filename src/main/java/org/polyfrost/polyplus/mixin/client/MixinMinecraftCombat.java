package org.polyfrost.polyplus.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import org.polyfrost.polyplus.server.bindings.CombatBindings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

//? if > 1.8.9 {
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?} else {
/*import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/** Apollo's combat options, applied the way Lunar Client applies them. */
@Mixin(Minecraft.class)
public abstract class MixinMinecraftCombat {
    //? if > 1.8.9 {
    @Shadow
    protected int missTime;

    @Shadow
    public HitResult hitResult;

    // Only the delay before the next click goes away; a missed swing still resets the attack strength
    @Inject(method = "startAttack", at = @At("HEAD"))
    private void polyplus$skipMissDelay(CallbackInfoReturnable<Boolean> cir) {
        if (hitResult != null && CombatBindings.skipsMissDelay(hitResult.getType() == HitResult.Type.BLOCK)) {
            missTime = 0;
        }
    }

    @ModifyExpressionValue(method = "startUseItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;isDestroying()Z"))
    private boolean polyplus$useWhileDigging(boolean destroying) {
        return destroying && !CombatBindings.allowDigAndUse;
    }

    @ModifyExpressionValue(method = "continueAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"))
    private boolean polyplus$digWhileUsing(boolean using) {
        return using && !CombatBindings.allowDigAndUse;
    }
    //?} else {
    /*@Shadow
    public HitResult hitResult;

    @Inject(method = "startAttack", at = @At("HEAD"))
    private void polyplus$skipMissDelay(CallbackInfo ci) {
        if (hitResult != null && CombatBindings.skipsMissDelay(hitResult.type == HitResult.Type.BLOCK)) {
            ((Minecraft) (Object) this).missTime = 0;
        }
    }

    @ModifyExpressionValue(method = "startUseItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;isMiningBlock()Z"))
    private boolean polyplus$useWhileDigging(boolean mining) {
        return mining && !CombatBindings.allowDigAndUse;
    }

    @ModifyExpressionValue(method = "continueAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;hasItemInUse()Z"))
    private boolean polyplus$digWhileUsing(boolean using) {
        return using && !CombatBindings.allowDigAndUse;
    }
    *///?}
}
