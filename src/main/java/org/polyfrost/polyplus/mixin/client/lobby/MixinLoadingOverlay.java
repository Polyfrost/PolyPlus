package org.polyfrost.polyplus.mixin.client.lobby;

//? if > 1.8.9 {
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.polyfrost.polyplus.client.gui.MainMenuReplacement;
import org.polyfrost.polyplus.client.gui.PolyPlusLobbyScreen;
import org.polyfrost.polyplus.client.gui.screens.ScreenShell;
import org.polyfrost.polyplus.client.gui.screens.connection.DisconnectedShellScreen;
import org.polyfrost.polyplus.client.gui.screens.connection.StatusMessageScreen;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.polyfrost.polyplus.client.lobby.StartupOverlay;
import org.polyfrost.polyplus.client.utils.ClientPlatform;
import org.spongepowered.asm.mixin.Final;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}

import java.util.Optional;
import java.util.function.Consumer;

@Mixin(value = LoadingOverlay.class, priority = 1500)
public class MixinLoadingOverlay {
    // Polydium draws the screen and its own bar at HEAD with the default order of 1000, then cancels
    @Unique
    private static final int POLYPLUS_BEFORE_OTHERS = 900;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private ReloadInstance reload;

    @Shadow
    @Final
    private boolean fadeIn;

    @Shadow
    private long fadeOutStart;

    @Shadow
    @Final
    private Consumer<Optional<Throwable>> onFinish;

    @Unique
    private boolean polyplus$branded;

    @Unique
    private StartupOverlay.@Nullable ReloadState polyplus$reloadState;

    @Unique
    private boolean polyplus$behindLobby;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void polyplus$claimInitialLoad(CallbackInfo ci) {
        boolean loaded = minecraft.isGameLoadFinished();
        polyplus$branded = StartupOverlay.begin(fadeIn, loaded);
        if (!polyplus$branded && StartupOverlay.ownsReload(fadeIn)) polyplus$reloadState = new StartupOverlay.ReloadState();
        polyplus$behindLobby = StartupOverlay.takesDownloadedPacks(fadeIn);
        if (!loaded || (polyplus$reloadState != null && !polyplus$behindLobby)) LobbyScene.noteReload(reload::isDone);
    }

    //? if >= 26.4 {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true, order = POLYPLUS_BEFORE_OTHERS)
    private void polyplus$drawLobby(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        float partial = graphics.partialTicks();
    //?} elif >= 26.1 {
    /*@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true, order = POLYPLUS_BEFORE_OTHERS)
    private void polyplus$drawLobby(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial, CallbackInfo ci) {
    *///?} else {
    /*@Inject(method = "render", at = @At("HEAD"), cancellable = true, order = POLYPLUS_BEFORE_OTHERS)
    private void polyplus$drawLobby(GuiGraphics graphics, int mouseX, int mouseY, float partial, CallbackInfo ci) {
    *///?}
        if (!polyplus$behindLobby || !polyplus$returnsToLobby(ClientPlatform.INSTANCE.currentScreen())) return;
        ci.cancel();
        StartupOverlay.lobbyFrame(minecraft, graphics, partial);
        polyplus$finishReload(graphics.guiWidth(), graphics.guiHeight());
        if (fadeOutStart > -1L) {
            StartupOverlay.releaseReload(minecraft);
            polyplus$close();
        }
    }

    //? if >= 26.4 {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void polyplus$drawReload(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        float partial = graphics.partialTicks();
    //?} elif >= 26.1 {
    /*@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void polyplus$drawReload(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial, CallbackInfo ci) {
    *///?} else {
    /*@Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void polyplus$drawReload(GuiGraphics graphics, int mouseX, int mouseY, float partial, CallbackInfo ci) {
    *///?}
        if (polyplus$reloadState == null) return;
        ci.cancel();
        polyplus$finishReload(graphics.guiWidth(), graphics.guiHeight());
        if (StartupOverlay.reloadFrame(minecraft, graphics, partial, polyplus$reloadState, reload.getActualProgress(), fadeOutStart > -1L)) {
            polyplus$close();
        }
    }

    //? if >= 26.4 {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void polyplus$drawStartup(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        float partial = graphics.partialTicks();
    //?} elif >= 26.1 {
    /*@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void polyplus$drawStartup(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial, CallbackInfo ci) {
    *///?} else {
    /*@Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void polyplus$drawStartup(GuiGraphics graphics, int mouseX, int mouseY, float partial, CallbackInfo ci) {
    *///?}
        if (!polyplus$takesFrame(graphics)) return;
        ci.cancel();
        //? if < 1.21.10
        /*polyplus$finishReload(graphics.guiWidth(), graphics.guiHeight());*/
        StartupOverlay.frame(minecraft, graphics, partial, reload.getActualProgress(), fadeOutStart > -1L);
    }

    // joining a world loads its pack before isLocalServer is set, so there the message screen keeps its progress bar
    @Unique
    private boolean polyplus$returnsToLobby(@Nullable Screen screen) {
        if (!MainMenuReplacement.enabled()) return false;
        if (screen instanceof PolyPlusLobbyScreen) return true;
        if (screen instanceof DisconnectedShellScreen disconnected) return disconnected.getShell() == ScreenShell.Lobby;
        return minecraft.isLocalServer() && (screen instanceof StatusMessageScreen || screen instanceof GenericMessageScreen);
    }

    @Unique
    private boolean polyplus$takesFrame(Object graphics) {
        if (!polyplus$branded) return false;
        //? if >= 26.1 {
        boolean visible = graphics.getClass() == GuiGraphicsExtractor.class;
        //?} else {
        /*boolean visible = graphics.getClass() == GuiGraphics.class;
        *///?}
        if (!visible) {
            polyplus$branded = false;
            StartupOverlay.abandon(reload.done());
            return false;
        }
        return true;
    }

    @Unique
    private void polyplus$finishReload(int width, int height) {
        if (fadeOutStart != -1L || !reload.isDone()) return;
        try {
            reload.checkExceptions();
            onFinish.accept(Optional.empty());
        } catch (Throwable error) {
            onFinish.accept(Optional.of(error));
        }
        fadeOutStart = System.currentTimeMillis();
        Screen screen = ClientPlatform.INSTANCE.currentScreen();
        if (screen == null) return;
        //? if >= 1.21.11 {
        screen.init(width, height);
        //?} else {
        /*screen.init(minecraft, width, height);
        *///?}
    }

    // the overlay is matched by identity
    @SuppressWarnings("ReferenceEquality")
    @Unique
    private void polyplus$close() {
        //? if >= 26.2 {
        if (minecraft.gui.overlay() == (Object) this) minecraft.gui.setOverlay(null);
        //?} else {
        /*if (minecraft.getOverlay() == (Object) this) minecraft.setOverlay(null);
        *///?}
    }
}
//?}
