package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import org.polyfrost.polyplus.client.PolyPlusBadge;
import org.polyfrost.polyplus.client.ServerTabNameAccess;
import org.polyfrost.polyplus.client.cosmetics.moments.Moments;
import org.polyfrost.polyplus.client.cosmetics.render.WearerJumps;
import org.polyfrost.polyplus.client.emoji.EmojiRegistry;
import org.polyfrost.polyplus.server.ServerIntegration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class MixinClientPacketListener {
    @Unique
    //? if >= 1.21.10 {
    private static final String POLYPLUS_SAME_THREAD = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V";
    //?} else {
    /*private static final String POLYPLUS_SAME_THREAD = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/util/thread/BlockableEventLoop;)V";
    *///?}

    @ModifyVariable(method = "sendChat(Ljava/lang/String;)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private String polyplus$emojiChat(String message) {
        return EmojiRegistry.toShortcodes(message);
    }

    @ModifyVariable(method = "sendCommand(Ljava/lang/String;)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private String polyplus$emojiCommand(String command) {
        return EmojiRegistry.commandToShortcodes(command);
    }

    @Inject(method = "handleLogin", at = @At("TAIL"))
    private void polyplus$serverSession(ClientboundLoginPacket packet, CallbackInfo ci) {
        ServerIntegration.onJoinGame();
    }

    @Inject(
            method = "handleRespawn",
            at = @At(value = "INVOKE", target = POLYPLUS_SAME_THREAD, shift = At.Shift.AFTER)
    )
    private void polyplus$respawnMoment(ClientboundRespawnPacket packet, CallbackInfo ci) {
        Moments.onRespawnPacket();
    }

    @Inject(method = "handleRespawn", at = @At("TAIL"))
    private void polyplus$respawnBreaksRings(ClientboundRespawnPacket packet, CallbackInfo ci) {
        WearerJumps.localRespawned();
    }

    @Inject(
            method = "handleMovePlayer",
            at = @At(value = "INVOKE", target = POLYPLUS_SAME_THREAD, shift = At.Shift.AFTER)
    )
    private void polyplus$positionSyncStarts(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        WearerJumps.localSyncStarted();
    }

    @Inject(method = "handleMovePlayer", at = @At("TAIL"))
    private void polyplus$positionSyncBreaksRings(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        WearerJumps.localSyncEnded();
    }

    @Inject(
            method = "handleTeleportEntity",
            at = @At(value = "INVOKE", target = POLYPLUS_SAME_THREAD, shift = At.Shift.AFTER)
    )
    private void polyplus$teleportBreaksRings(ClientboundTeleportEntityPacket packet, CallbackInfo ci) {
        WearerJumps.entityTeleported(packet);
    }

    @Inject(method = "handleAddEntity", at = @At("TAIL"))
    private void polyplus$appearBreaksRings(ClientboundAddEntityPacket packet, CallbackInfo ci) {
        WearerJumps.entityAppeared(packet.getId());
    }

    @Inject(method = "handlePlayerInfoUpdate", at = @At("TAIL"))
    private void polyplus$tabInfoUpdated(ClientboundPlayerInfoUpdatePacket packet, CallbackInfo ci) {
        if (packet.actions().contains(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME)) {
            ClientPacketListener listener = (ClientPacketListener) (Object) this;
            for (ClientboundPlayerInfoUpdatePacket.Entry entry : packet.entries()) {
                PlayerInfo info = listener.getPlayerInfo(entry.profileId());
                if (info != null) ((ServerTabNameAccess) info).polyplus$setServerTabName(entry.displayName());
            }
        }
        PolyPlusBadge.tabLayoutDirty = true;
    }

    @Inject(method = "handlePlayerInfoRemove", at = @At("TAIL"))
    private void polyplus$tabInfoRemoved(ClientboundPlayerInfoRemovePacket packet, CallbackInfo ci) {
        PolyPlusBadge.tabLayoutDirty = true;
    }

    @Inject(method = "handleSetPlayerTeamPacket", at = @At("TAIL"))
    private void polyplus$tabTeamChanged(ClientboundSetPlayerTeamPacket packet, CallbackInfo ci) {
        PolyPlusBadge.tabLayoutDirty = true;
    }
}
//?} else {
/*import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.packet.c2s.play.ChatMessageC2SPacket;
import net.minecraft.network.packet.s2c.play.AddPlayerS2CPacket;
import net.minecraft.network.packet.s2c.play.CustomPayloadS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTeleportS2CPacket;
import net.minecraft.network.packet.s2c.play.LoginS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerInfoS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerMoveS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.TeamS2CPacket;
import org.polyfrost.polyplus.client.PolyPlusBadge;
import org.polyfrost.polyplus.client.ServerTabNameAccess;
import org.polyfrost.polyplus.client.cosmetics.moments.MomentChannel;
import org.polyfrost.polyplus.client.cosmetics.moments.Moments;
import org.polyfrost.polyplus.client.cosmetics.render.WearerJumps;
import org.polyfrost.polyplus.client.emoji.EmojiRegistry;
import org.polyfrost.polyplus.client.network.p2p.P2PSessionManager;
import org.polyfrost.polyplus.server.ServerChannels;
import org.polyfrost.polyplus.server.ServerIntegration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class MixinClientPacketListener {
    @ModifyVariable(method = "sendPacket", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Packet<?> polyplus$emojiChat(Packet<?> packet) {
        if (packet instanceof ChatMessageC2SPacket chat) {
            String message = chat.getMessage();
            String converted = message.startsWith("/") ? EmojiRegistry.commandToShortcodes(message) : EmojiRegistry.toShortcodes(message);
            if (!converted.equals(message)) {
                return new ChatMessageC2SPacket(converted);
            }
        }
        return packet;
    }

    @Inject(method = "closeWorld", at = @At("HEAD"))
    private void polyplus$onDisconnect(CallbackInfo ci) {
        P2PSessionManager.onClientDisconnected();
        ServerIntegration.onDisconnect();
        MomentChannel.reset();
    }

    @Inject(
        method = "handleCustomPayload",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/PacketUtils;ensureOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/handler/PacketHandler;Lnet/minecraft/util/thread/BlockableEventLoop;)V",
            shift = At.Shift.AFTER
        )
    )
    private void polyplus$serverChannels(CustomPayloadS2CPacket packet, CallbackInfo ci) {
        ServerChannels.onLegacyPayload(packet.getChannel(), packet.getData());
        MomentChannel.onLegacyPayload(packet.getChannel(), packet.getData());
    }

    @Inject(method = "handleLogin", at = @At("TAIL"))
    private void polyplus$serverSession(LoginS2CPacket packet, CallbackInfo ci) {
        ServerIntegration.onJoinGame();
    }

    @Inject(
        method = "handlePlayerRespawn",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/PacketUtils;ensureOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/handler/PacketHandler;Lnet/minecraft/util/thread/BlockableEventLoop;)V",
            shift = At.Shift.AFTER
        )
    )
    private void polyplus$respawnMoment(PlayerRespawnS2CPacket packet, CallbackInfo ci) {
        Moments.onRespawnPacket();
    }

    @Inject(method = "handlePlayerRespawn", at = @At("TAIL"))
    private void polyplus$respawned(PlayerRespawnS2CPacket packet, CallbackInfo ci) {
        WearerJumps.localRespawned();
        ServerChannels.onLegacyRespawn();
    }

    @Inject(
        method = "handlePlayerMove",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/PacketUtils;ensureOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/handler/PacketHandler;Lnet/minecraft/util/thread/BlockableEventLoop;)V",
            shift = At.Shift.AFTER
        )
    )
    private void polyplus$positionSyncStarts(PlayerMoveS2CPacket packet, CallbackInfo ci) {
        WearerJumps.localSyncStarted();
    }

    @Inject(method = "handlePlayerMove", at = @At("TAIL"))
    private void polyplus$positionSyncBreaksRings(PlayerMoveS2CPacket packet, CallbackInfo ci) {
        WearerJumps.localSyncEnded();
    }

    @Inject(
        method = "handleEntityTeleport",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/PacketUtils;ensureOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/handler/PacketHandler;Lnet/minecraft/util/thread/BlockableEventLoop;)V",
            shift = At.Shift.AFTER
        )
    )
    private void polyplus$teleportBreaksRings(EntityTeleportS2CPacket packet, CallbackInfo ci) {
        WearerJumps.entityTeleported(packet);
    }

    @Inject(method = "handleAddPlayer", at = @At("TAIL"))
    private void polyplus$appearBreaksRings(AddPlayerS2CPacket packet, CallbackInfo ci) {
        WearerJumps.entityAppeared(packet.getId());
    }

    @Inject(method = "handlePlayerInfo", at = @At("TAIL"))
    private void polyplus$tabInfoUpdated(PlayerInfoS2CPacket packet, CallbackInfo ci) {
        PlayerInfoS2CPacket.Action action = packet.getAction();
        if (action == PlayerInfoS2CPacket.Action.ADD_PLAYER || action == PlayerInfoS2CPacket.Action.UPDATE_DISPLAY_NAME) {
            ClientPacketListener listener = (ClientPacketListener) (Object) this;
            for (PlayerInfoS2CPacket.Entry entry : packet.getEntries()) {
                PlayerInfo info = listener.getPlayerInfo(entry.getProfile().getId());
                if (info != null) ((ServerTabNameAccess) info).polyplus$setServerTabName(entry.getDisplayName());
            }
        }
        PolyPlusBadge.tabLayoutDirty = true;
    }

    @Inject(method = "handleTeam", at = @At("TAIL"))
    private void polyplus$tabTeamChanged(TeamS2CPacket packet, CallbackInfo ci) {
        PolyPlusBadge.tabLayoutDirty = true;
    }
}
*///?}
