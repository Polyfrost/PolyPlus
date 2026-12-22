package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import net.minecraft.client.gui.screens.Screen;
import org.polyfrost.polyplus.client.gui.MainMenuReplacement;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.polyfrost.polyplus.client.gui.screens.connection.TerrainCard;
import org.polyfrost.polyplus.compat.Mods;
import org.spongepowered.asm.mixin.Unique;

//? if >= 1.21.9 {
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.util.Util;
//?} else {
/*import java.util.function.BooleanSupplier;
*///?}

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}

//? if >= 1.21.9 {
import net.minecraft.client.gui.screens.LevelLoadingScreen;
//?} else {
/*import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import org.spongepowered.asm.mixin.Final;
*///?}

//? if >= 1.21.9 {
@Mixin(LevelLoadingScreen.class)
//?} else {
/*@Mixin(ReceivingLevelScreen.class)
*///?}
public abstract class MixinLevelLoadingScreen {
    //? if >= 1.21.9 {
    @Shadow
    private LevelLoadingScreen.Reason reason;
    //?} else {
    /*@Shadow @Final private ReceivingLevelScreen.Reason reason;
    *///?}

    @Unique
    private TerrainCard.@Nullable Claim polyplus$card;

    //? if >= 1.21.9 {
    @Shadow
    private LevelLoadTracker loadTracker;

    @Shadow
    private float smoothedProgress;

    @Shadow
    private long lastNarration;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void polyplus$claimCard(LevelLoadTracker tracker, LevelLoadingScreen.Reason reason, CallbackInfo ci) {
        polyplus$card = TerrainCard.claim(reason == LevelLoadingScreen.Reason.OTHER);
    }
    //?} else {
    /*@Inject(method = "<init>", at = @At("RETURN"))
    private void polyplus$claimCard(BooleanSupplier levelReceived, ReceivingLevelScreen.Reason reason, CallbackInfo ci) {
        polyplus$card = TerrainCard.claim(reason == ReceivingLevelScreen.Reason.OTHER);
    }
    *///?}

    @WrapMethod(
            //? if >= 26.1 {
            method = "extractRenderState"
            //?} else {
            /*method = "render"
            *///?}
    )
    private void polyplus$inline$drawCard(
            //? if >= 26.1 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphics graphics,
            *///?}
        //? if < 26.4
        //int mouseX, int mouseY, float tickDelta,
            Operation<Void> original
    ) {
        TerrainCard.Claim card = polyplus$card;
        //? if >= 1.21.9 {
        if (card != null && reason == LevelLoadingScreen.Reason.OTHER
                && TerrainCard.draw(graphics, card, loadTracker.hasProgress() ? smoothedProgress : -1f)) {
            long now = Util.getMillis();
            if (now - lastNarration > 2000L) {
                lastNarration = now;
                ((Screen) (Object) this).triggerImmediateNarration(true);
            }
            return;
        }
        //?} else {
        /*if (card != null && reason == ReceivingLevelScreen.Reason.OTHER && TerrainCard.draw(graphics, card, -1f)) return;
        *///?}
        //? if >= 26.4 {
        original.call(graphics);
        //?} else
        /*original.call(graphics, mouseX, mouseY, tickDelta);*/
    }

    @Inject(method = "onClose", at = @At("HEAD"))
    private void polyplus$releaseCard(CallbackInfo ci) {
        polyplus$card = null;
        TerrainCard.release();
    }

    @WrapMethod(
            //? if >= 26.1 {
            method = "extractBackground"
            //?} else {
            /*method = "renderBackground"
            *///?}
    )
    private void polyplus$inline$darkJoinBackground(
            //? if >= 26.1 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphics graphics,
            *///?}
        //? if < 26.4
        //int mouseX, int mouseY, float tickDelta,
            Operation<Void> original
    ) {
        //? if >= 1.21.9 {
        boolean ours = reason == LevelLoadingScreen.Reason.OTHER;
        //?} else {
        /*boolean ours = reason == ReceivingLevelScreen.Reason.OTHER;
        *///?}
        if (ours && MainMenuReplacement.enabled() && !Mods.INSTANCE.getSmoothLoadingScreen()) {
            Screen self = (Screen) (Object) this;
            graphics.fill(0, 0, self.width, self.height, 0xFF0B1013);
            return;
        }
        //? if >= 26.4 {
        original.call(graphics);
        //?} else
        /*original.call(graphics, mouseX, mouseY, tickDelta);*/
    }
}
//?} else {
/*import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.polyfrost.polyplus.client.gui.screens.connection.TerrainCard;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(ReceivingLevelScreen.class)
public class MixinLevelLoadingScreen {
    @Unique
    private TerrainCard.@Nullable Claim polyplus$card;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void polyplus$claimCard(ClientPacketListener networkHandler, CallbackInfo ci) {
        polyplus$card = TerrainCard.claim(true);
    }

    @WrapMethod(method = "render")
    private void polyplus$drawCard(int mouseX, int mouseY, float tickDelta, Operation<Void> original) {
        TerrainCard.Claim card = polyplus$card;
        if (card != null && TerrainCard.draw(card, -1f)) return;
        original.call(mouseX, mouseY, tickDelta);
    }
}
*///?}
