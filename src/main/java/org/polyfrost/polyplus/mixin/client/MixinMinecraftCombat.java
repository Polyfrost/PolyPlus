package org.polyfrost.polyplus.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import org.objectweb.asm.Opcodes;
import org.polyfrost.polyplus.server.bindings.CombatBindings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

//? if > 1.8.9 {
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;
//? if >= 1.21.11
import net.minecraft.core.component.DataComponents;
//?} else {
/*import net.minecraft.client.options.KeyBinding;
import net.minecraft.world.HitResult;
*///?}

@Mixin(Minecraft.class)
public abstract class MixinMinecraftCombat {
    //? if > 1.8.9 {
    @Shadow
    private boolean startAttack() {
        throw new AssertionError();
    }

    // Vanilla throws away clicks made while an item is in use, and a short one is never seen as a held button
    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;consumeClick()Z"))
    private boolean polyplus$digClickWhileUsing(KeyMapping key, Operation<Boolean> original) {
        boolean clicked = original.call(key);
        Minecraft minecraft = (Minecraft) (Object) this;
        if (clicked && CombatBindings.allowDigAndUse && key == minecraft.options.keyAttack && minecraft.player.isUsingItem()
            //? if >= 1.21.11
            && !minecraft.player.getMainHandItem().has(DataComponents.PIERCING_WEAPON)
            && minecraft.hitResult != null && minecraft.hitResult.getType() == HitResult.Type.BLOCK) {
            startAttack();
        }
        return clicked;
    }

    @WrapWithCondition(method = "startAttack", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;missTime:I", opcode = Opcodes.PUTFIELD))
    private boolean polyplus$missCooldown(Minecraft minecraft, int ticks) {
        return !CombatBindings.disableMissPenalty;
    }

    @WrapWithCondition(method = "startAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;resetAttackStrengthTicker()V"))
    private boolean polyplus$missStrengthReset(LocalPlayer player) {
        return !CombatBindings.disableMissPenalty;
    }

    @ModifyExpressionValue(method = "startUseItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;isDestroying()Z"))
    private boolean polyplus$useWhileDigging(boolean destroying) {
        return destroying && !CombatBindings.allowDigAndUse;
    }

    @ModifyExpressionValue(method = "continueAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"))
    private boolean polyplus$digWhileUsing(boolean using) {
        return using && !CombatBindings.allowDigAndUse;
    }

    @ModifyExpressionValue(method = {"startAttack", "continueAttack"}, at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;missTime:I", opcode = Opcodes.GETFIELD))
    private int polyplus$blockMissCooldown(int ticks) {
        HitResult hit = ((Minecraft) (Object) this).hitResult;
        return CombatBindings.missTime(ticks, hit != null && hit.getType() == HitResult.Type.BLOCK);
    }
    //?} else {
    /*@Shadow
    private void doAttack() {
        throw new AssertionError();
    }

    // Vanilla throws away clicks made while an item is in use, and a short one is never seen as a held button
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/options/KeyBinding;consumeClick()Z"))
    private boolean polyplus$digClickWhileUsing(KeyBinding key, Operation<Boolean> original) {
        boolean clicked = original.call(key);
        Minecraft minecraft = (Minecraft) (Object) this;
        if (clicked && CombatBindings.allowDigAndUse && key == minecraft.options.attackKey && minecraft.player.hasItemInUse()
            && minecraft.crosshairTarget != null && minecraft.crosshairTarget.type == HitResult.Type.BLOCK) {
            doAttack();
        }
        return clicked;
    }

    @WrapWithCondition(method = "doAttack", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;attackCooldown:I", opcode = Opcodes.PUTFIELD))
    private boolean polyplus$missCooldown(Minecraft minecraft, int ticks) {
        return !CombatBindings.disableMissPenalty;
    }

    @ModifyExpressionValue(method = {"doAttack", "handleMouseDown"}, at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;attackCooldown:I", opcode = Opcodes.GETFIELD))
    private int polyplus$blockMissCooldown(int ticks) {
        HitResult hit = ((Minecraft) (Object) this).crosshairTarget;
        return CombatBindings.missTime(ticks, hit != null && hit.type == HitResult.Type.BLOCK);
    }

    @ModifyExpressionValue(method = "doUse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/ClientPlayerInteractionManager;isMiningBlock()Z"))
    private boolean polyplus$useWhileDigging(boolean mining) {
        return mining && !CombatBindings.allowDigAndUse;
    }

    @ModifyExpressionValue(method = "handleMouseDown", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/living/player/LocalClientPlayerEntity;hasItemInUse()Z"))
    private boolean polyplus$digWhileUsing(boolean using) {
        return using && !CombatBindings.allowDigAndUse;
    }
    *///?}
}
