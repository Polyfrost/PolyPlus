package org.polyfrost.polyplus.mixin.client.network;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import org.polyfrost.polyplus.client.resourcepack.PackHttpBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//? if >= 1.21.6 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.server.dialog.Dialog;
import org.polyfrost.polyplus.client.gui.pausescreen.PauseStage;
//?}

@Mixin(ClientCommonPacketListenerImpl.class)
public class MixinClientCommonPacketListenerImpl {
    @ModifyExpressionValue(
        method = "handleResourcePackPush",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/common/ClientboundResourcePackPushPacket;url()Ljava/lang/String;"
        )
    )
    private String polyplus$redirectP2PPackUrl(String original) {
        String rewritten = PackHttpBridge.INSTANCE.rewrite(original);
        return rewritten != null ? rewritten : original;
    }

    //? if >= 1.21.6 {
    @WrapOperation(
        method = "handleShowDialog",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientCommonPacketListenerImpl;showDialog(Lnet/minecraft/core/Holder;Lnet/minecraft/client/gui/screens/Screen;)V"
        )
    )
    private void polyplus$serverDialog(ClientCommonPacketListenerImpl listener, Holder<Dialog> dialog, Screen screen, Operation<Void> original) {
        PauseStage.serverOpening(() -> original.call(listener, dialog, screen));
    }
    //?}
}
//?} else {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import org.polyfrost.polyplus.client.resourcepack.PackHttpBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPlayNetworkHandler.class)
public class MixinClientCommonPacketListenerImpl {
    @ModifyExpressionValue(
        method = "handleResourcePack",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/packet/s2c/play/ResourcePackS2CPacket;getUrl()Ljava/lang/String;"
        )
    )
    private String polyplus$redirectP2PPackUrl(String original) {
        String rewritten = PackHttpBridge.INSTANCE.rewrite(original);
        return rewritten != null ? rewritten : original;
    }
}
*///?}
