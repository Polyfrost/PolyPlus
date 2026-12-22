package org.polyfrost.polyplus.mixin.client.lobby;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.main.GameConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import org.polyfrost.polyplus.client.lobby.LobbyCapture;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.polyfrost.polyplus.client.lobby.StartupOverlay;
import org.polyfrost.polyplus.client.gui.pausescreen.PauseRouter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MixinMinecraft {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void polyplus$noteQuickPlay(GameConfig config, CallbackInfo ci) {
        StartupOverlay.noteQuickPlay(config.quickPlay.isEnabled());
    }

    @Inject(method = "runTick", at = @At("HEAD"))
    private void polyplus$stepLobbyClock(boolean advanceGameTime, CallbackInfo ci) {
        LobbyScene.onFrameStart();
    }

    //? if >= 26.2 {
    @ModifyExpressionValue(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;isPausing()Z"))
    //?} else {
    /*@ModifyExpressionValue(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;isPauseScreen()Z"))
    *///?}
    private boolean polyplus$holdPause(boolean original) {
        return original || PauseRouter.holdsPause();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void polyplus$tickLobby(CallbackInfo ci) {
        LobbyScene.onClientTick();
        LobbyCapture.onClientTick();
    }

    //? if >= 1.21.10 {
    @Inject(method = "setLevel", at = @At("HEAD"))
    private void polyplus$releaseLobby(ClientLevel level, CallbackInfo ci) {
        LobbyScene.stop();
    }
    //?} else {
    /*@Inject(method = "setLevel", at = @At("HEAD"))
    private void polyplus$releaseLobby(CallbackInfo ci) {
        LobbyScene.stop();
    }
    *///?}

    //? if >= 1.21.11 {
    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("HEAD"))
    private void polyplus$captureOnLeave(Screen screen, boolean keepResourcePacks, boolean stopSound, CallbackInfo ci) {
        if (((Minecraft) (Object) this).isRunning()) LobbyCapture.onLeave();
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("RETURN"))
    private void polyplus$landLeaveCapture(Screen screen, boolean keepResourcePacks, boolean stopSound, CallbackInfo ci) {
        LobbyCapture.drain();
    }
    //?} else {
    /*@Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V", at = @At("HEAD"))
    private void polyplus$captureOnLeave(Screen screen, boolean keepResourcePacks, CallbackInfo ci) {
        if (((Minecraft) (Object) this).isRunning()) LobbyCapture.onLeave();
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V", at = @At("RETURN"))
    private void polyplus$landLeaveCapture(Screen screen, boolean keepResourcePacks, CallbackInfo ci) {
        LobbyCapture.drain();
    }
    *///?}

    //? if >= 1.21.11 {
    @Inject(method = "updateLevelInEngines(Lnet/minecraft/client/multiplayer/ClientLevel;Z)V", at = @At("HEAD"))
    private void polyplus$releaseLobbyEngines(ClientLevel level, boolean stopSound, CallbackInfo ci) {
        if (level == null) LobbyScene.stop();
    }
    //?} else {
    /*@Inject(method = "updateLevelInEngines", at = @At("HEAD"))
    private void polyplus$releaseLobbyEngines(ClientLevel level, CallbackInfo ci) {
        if (level == null) LobbyScene.stop();
    }
    *///?}

    @WrapMethod(method = "pauseGame")
    private void polyplus$noLobbyPause(boolean pauseOnly, Operation<Void> original) {
        if (!LobbyScene.terrainActive()) original.call(pauseOnly);
    }
}
//?} else {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.render.platform.GLX;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import org.polyfrost.compose.minecraft.screen.ComposeScreen;
import org.polyfrost.polyplus.client.gui.pausescreen.PauseRouter;
import org.polyfrost.polyplus.client.lobby.LobbyCapture;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;

@Mixin(Minecraft.class)
public class MixinMinecraft {
    @Shadow
    volatile boolean running;

    @Unique
    private @Nullable Runnable polyplus$pendingScreenshot;

    @WrapOperation(method = "handleGuiKeyBindings", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Screenshot;take(Ljava/io/File;IILcom/mojang/blaze3d/pipeline/RenderTarget;)Lnet/minecraft/network/chat/Component;"))
    private @Nullable Component polyplus$deferComposeScreenshot(File dir, int width, int height, RenderTarget target, Operation<Component> original) {
        Minecraft self = (Minecraft) (Object) this;
        if (!(self.screen instanceof ComposeScreen)) return original.call(dir, width, height, target);
        polyplus$pendingScreenshot = () -> {
            Component message = original.call(dir, width, height, target);
            if (message != null) self.gui.getChat().addMessage(message);
        };
        return null;
    }

    @WrapWithCondition(method = "handleGuiKeyBindings", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;addMessage(Lnet/minecraft/network/chat/Component;)V"))
    private boolean polyplus$skipDeferredScreenshotMessage(ChatComponent chat, @Nullable Component message) {
        return message != null;
    }

    @Inject(method = "runGame", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;draw(II)V", shift = At.Shift.AFTER))
    private void polyplus$takeDeferredScreenshot(CallbackInfo ci) {
        Runnable pending = polyplus$pendingScreenshot;
        if (pending == null) return;
        polyplus$pendingScreenshot = null;
        pending.run();
    }

    @Inject(method = "runGame", at = @At("HEAD"))
    private void polyplus$stepLobbyClock(CallbackInfo ci) {
        LobbyScene.onFrameStart();
    }

    @ModifyExpressionValue(method = "runGame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;isPauseScreen()Z"))
    private boolean polyplus$holdPause(boolean original) {
        return original || PauseRouter.holdsPause();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void polyplus$tickLobby(CallbackInfo ci) {
        LobbyScene.onClientTick();
        LobbyCapture.onClientTick();
    }

    @Inject(method = "setWorld(Lnet/minecraft/client/multiplayer/ClientLevel;Ljava/lang/String;)V", at = @At("HEAD"))
    private void polyplus$releaseLobby(ClientLevel world, String message, CallbackInfo ci) {
        LobbyScene.stop();
    }

    @Inject(method = "setWorld(Lnet/minecraft/client/multiplayer/ClientLevel;Ljava/lang/String;)V", at = @At("HEAD"))
    private void polyplus$captureOnLeave(ClientLevel world, String message, CallbackInfo ci) {
        if (world == null && running) LobbyCapture.onLeave();
    }

    @Inject(method = "setWorld(Lnet/minecraft/client/multiplayer/ClientLevel;Ljava/lang/String;)V", at = @At("RETURN"))
    private void polyplus$landLeaveCapture(ClientLevel world, String message, CallbackInfo ci) {
        if (world == null) LobbyCapture.drain();
    }

    @WrapMethod(method = "pauseGame")
    private void polyplus$noLobbyPause(Operation<Void> original) {
        if (LobbyScene.terrainActive()) return;
        original.call();
    }

    @Inject(method = "runGame", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;draw(II)V"))
    private void polyplus$disableExtraTextureUnitsBeforeBlit(CallbackInfo ci) {
        for (int unit = 1; unit <= 3; unit++) {
            GlStateManager.activeTexture(GLX.GL_TEXTURE0 + unit);
            GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GlStateManager.disableTexture();
        }
        GlStateManager.activeTexture(GLX.GL_TEXTURE0);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
    }
}
*///?}
