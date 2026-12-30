package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import org.polyfrost.lint.annotations.AllowInjector;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import org.polyfrost.polyplus.client.launcher.SessionRefresh;
import org.polyfrost.polyplus.client.network.http.MinecraftLoginGate;
import org.spongepowered.asm.mixin.Final;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
//? if >= 26.4 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.polyfrost.polyplus.client.network.ProtocolSpoof;
import org.spongepowered.asm.mixin.injection.At;
//?}

@Mixin(ClientHandshakePacketListenerImpl.class)
public class MixinClientHandshakePacketListenerImpl {
    @Shadow
    @Final
    private ServerData serverData;

    //? if >= 26.4 {
    // the key exchange signs the protocol version, so it has to match the one in the handshake
    @ModifyExpressionValue(method = "handleKey", at = @At(value = "INVOKE", target = "Lnet/minecraft/WorldVersion;protocolVersion()I"))
    private int polyplus$spoofProtocol(int protocol) {
        return ProtocolSpoof.protocolFor(this.serverData, protocol);
    }
    //?}

    @Shadow
    @Final
    private Connection connection;

    @WrapMethod(method = "authenticateServer")
    @AllowInjector.OriginalCall(reason = "Joining the session again after a token refresh needs the call again")
    private @Nullable Component polyplus$refreshExpiredSession(String digest, Operation<Component> original) {
        SessionRefresh.beforeAuthenticate();
        boolean held = MinecraftLoginGate.begin(this.connection);
        try {
            Component error = original.call(digest);
            boolean disconnects = this.serverData == null || !this.serverData.isLan();
            if (!disconnects) {
                return error;
            }
            while (error != null) {
                if (SessionRefresh.isInvalidSession(error)) {
                    if (!SessionRefresh.refreshAfterRejection()) {
                        SessionRefresh.onInvalidSession();
                        return error;
                    }
                } else if (SessionRefresh.isServersUnavailable(error)) {
                    if (!SessionRefresh.retryAfterUnavailable()) {
                        SessionRefresh.onServersUnavailable();
                        return error;
                    }
                } else {
                    return SessionRefresh.withBanDetails(error);
                }
                error = original.call(digest);
            }
            return null;
        } finally {
            MinecraftLoginGate.end(this.connection, held);
        }
    }
}
//?} else {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.exceptions.AuthenticationUnavailableException;
import com.mojang.authlib.exceptions.InvalidCredentialsException;
import com.mojang.authlib.minecraft.MinecraftSessionService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Session;
import net.minecraft.client.network.handler.ClientLoginNetworkHandler;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.Connection;
import net.minecraft.network.packet.s2c.login.HelloS2CPacket;
import org.polyfrost.polyplus.client.launcher.SessionRefresh;
import org.polyfrost.polyplus.client.network.http.MinecraftLoginGate;
import org.polyfrost.lint.annotations.AllowInjector;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLoginNetworkHandler.class)
public class MixinClientHandshakePacketListenerImpl {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private Connection connection;

    @WrapMethod(method = "handleHello")
    private void polyplus$holdLoginGate(HelloS2CPacket packet, Operation<Void> original) {
        SessionRefresh.beforeAuthenticate();
        boolean held = MinecraftLoginGate.begin(this.connection);
        try {
            original.call(packet);
        } finally {
            MinecraftLoginGate.end(this.connection, held);
        }
    }

    @AllowInjector.OriginalCall(reason = "Joining the session again after a token refresh needs the call again")
    @WrapOperation(
        method = "handleHello",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/authlib/minecraft/MinecraftSessionService;joinServer(Lcom/mojang/authlib/GameProfile;Ljava/lang/String;Ljava/lang/String;)V",
            remap = false
        )
    )
    private void polyplus$refreshExpiredSession(
        MinecraftSessionService service,
        GameProfile profile,
        String accessToken,
        String serverId,
        Operation<Void> original
    ) {
        ServerData server = this.minecraft.getCurrentServer();
        if (server != null && server.isLocal()) {
            original.call(service, profile, accessToken, serverId);
            return;
        }
        GameProfile joining = profile;
        String token = accessToken;
        while (true) {
            try {
                original.call(service, joining, token, serverId);
                return;
            } catch (Exception failed) {
                if (failed instanceof InvalidCredentialsException) {
                    if (!SessionRefresh.refreshAfterRejection()) {
                        SessionRefresh.onInvalidSession();
                        throw failed;
                    }
                } else if (failed instanceof AuthenticationUnavailableException) {
                    if (!SessionRefresh.retryAfterUnavailable()) {
                        SessionRefresh.onServersUnavailable();
                        throw failed;
                    }
                } else {
                    throw failed;
                }
            }
            Session session = this.minecraft.getSession();
            joining = session.getProfile();
            token = session.getAccessToken();
        }
    }

    @Inject(method = "handleLoginSuccess", at = @At("TAIL"))
    private void polyplus$loginSucceeded(CallbackInfo ci) {
        MinecraftLoginGate.onLoginSettled(this.connection);
    }

    @Inject(method = "onDisconnect", at = @At("HEAD"))
    private void polyplus$loginDisconnected(CallbackInfo ci) {
        MinecraftLoginGate.onLoginSettled(this.connection);
    }
}
*///?}
