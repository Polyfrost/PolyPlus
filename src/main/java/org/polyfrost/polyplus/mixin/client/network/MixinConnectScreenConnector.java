package org.polyfrost.polyplus.mixin.client.network;

//? if >= 26.4 {
import net.minecraft.client.multiplayer.ServerData;
import org.polyfrost.polyplus.client.network.ProtocolSpoof;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// the anonymous "Server Connector" thread started by ConnectScreen#connect
@Mixin(targets = "net.minecraft.client.gui.screens.ConnectScreen$1")
public class MixinConnectScreenConnector {
    @Shadow
    @Final
    ServerData val$server;

    @Inject(method = "run", at = @At("HEAD"))
    private void polyplus$pingForProtocol(CallbackInfo ci) {
        ProtocolSpoof.pingIfMissing(this.val$server);
    }
}
//?} else if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.network.Connection;
import net.minecraft.text.LiteralText;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// the anonymous "Server Connector" thread started by ConnectScreen#connect
@Mixin(targets = "net.minecraft.client.gui.screens.ConnectScreen$04471202")
public class MixinConnectScreenConnector {
    @Shadow
    @Final
    ConnectScreen f_42681527;

    // vanilla checks aborted only before the DNS lookup, so a join cancelled after that would still log in
    @ModifyExpressionValue(
            method = "run",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;connect(Ljava/net/InetAddress;IZ)Lnet/minecraft/network/Connection;")
    )
    private Connection polyplus$dropAborted(Connection connection) {
        ConnectScreen screen = this.f_42681527;
        synchronized (screen) {
            screen.connection = connection;
            if (screen.aborted) connection.disconnect(new LiteralText("Aborted"));
        }
        return connection;
    }
}
*///?}
