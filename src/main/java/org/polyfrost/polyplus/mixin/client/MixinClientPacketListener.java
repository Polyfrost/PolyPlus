package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.entity.SignBlockEntity;
//? if >= 26.3 {
import net.minecraft.world.level.block.entity.SignTextSlot;
//?}
//? if >= 26.2 {
import net.minecraft.client.gui.Gui;
//?} else {
/*import net.minecraft.client.Minecraft;
*///?}
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import org.polyfrost.polyplus.client.PolyPlusBadge;
import org.polyfrost.polyplus.client.cosmetics.moments.Moments;
import org.polyfrost.polyplus.client.cosmetics.render.WearerJumps;
import org.polyfrost.polyplus.client.emoji.EmojiRegistry;
import org.polyfrost.polyplus.client.gui.pausescreen.PauseStage;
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

    //? if >= 26.3 {
    @WrapOperation(
        method = "handleOpenSignEditor",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;openTextEdit(Lnet/minecraft/world/level/block/entity/SignBlockEntity;Lnet/minecraft/world/level/block/entity/SignTextSlot;)V")
    )
    private void polyplus$serverSignEditor(LocalPlayer player, SignBlockEntity sign, SignTextSlot slot, Operation<Void> original) {
        PauseStage.serverOpening(() -> original.call(player, sign, slot));
    }
    //?} else {
    /*@WrapOperation(
        method = "handleOpenSignEditor",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;openTextEdit(Lnet/minecraft/world/level/block/entity/SignBlockEntity;Z)V")
    )
    private void polyplus$serverSignEditor(LocalPlayer player, SignBlockEntity sign, boolean front, Operation<Void> original) {
        PauseStage.serverOpening(() -> original.call(player, sign, front));
    }
    *///?}

    //? if >= 26.2 {
    @WrapOperation(
        method = "handleOpenBook",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V")
    )
    private void polyplus$serverBook(Gui gui, Screen screen, Operation<Void> original) {
        PauseStage.serverOpening(() -> original.call(gui, screen));
    }
    //?} else {
    /*@WrapOperation(
        method = "handleOpenBook",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V")
    )
    private void polyplus$serverBook(Minecraft minecraft, Screen screen, Operation<Void> original) {
        PauseStage.serverOpening(() -> original.call(minecraft, screen));
    }
    *///?}

    @Inject(method = "handlePlayerInfoUpdate", at = @At("TAIL"))
    private void polyplus$tabInfoUpdated(ClientboundPlayerInfoUpdatePacket packet, CallbackInfo ci) {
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
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.network.packet.Packet;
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
import org.polyfrost.polyplus.client.cosmetics.moments.MomentChannel;
import org.polyfrost.polyplus.client.cosmetics.moments.Moments;
import org.polyfrost.polyplus.client.cosmetics.render.WearerJumps;
import org.polyfrost.polyplus.client.emoji.EmojiRegistry;
import org.polyfrost.polyplus.client.gui.pausescreen.PauseStage;
import org.polyfrost.polyplus.client.network.p2p.P2PSessionManager;
import org.polyfrost.polyplus.server.ServerChannels;
import org.polyfrost.polyplus.server.ServerIntegration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class MixinClientPacketListener {
    @ModifyVariable(method = "sendPacket", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Packet polyplus$emojiChat(Packet packet) {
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
            target = "Lnet/minecraft/network/PacketUtils;ensureOnSameThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/handler/PacketHandler;Lnet/minecraft/util/BlockableEventLoop;)V",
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
            target = "Lnet/minecraft/network/PacketUtils;ensureOnSameThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/handler/PacketHandler;Lnet/minecraft/util/BlockableEventLoop;)V",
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
            target = "Lnet/minecraft/network/PacketUtils;ensureOnSameThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/handler/PacketHandler;Lnet/minecraft/util/BlockableEventLoop;)V",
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
            target = "Lnet/minecraft/network/PacketUtils;ensureOnSameThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/handler/PacketHandler;Lnet/minecraft/util/BlockableEventLoop;)V",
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

    @WrapOperation(
        method = "handleOpenSignEditor",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/living/player/LocalClientPlayerEntity;openSignEditor(Lnet/minecraft/block/entity/SignBlockEntity;)V")
    )
    private void polyplus$serverSignEditor(LocalClientPlayerEntity player, SignBlockEntity sign, Operation<Void> original) {
        PauseStage.serverOpening(() -> original.call(player, sign));
    }

    @WrapOperation(
        method = "handleCustomPayload",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;openScreen(Lnet/minecraft/client/gui/screen/Screen;)V")
    )
    private void polyplus$serverBook(Minecraft minecraft, Screen screen, Operation<Void> original) {
        PauseStage.serverOpening(() -> original.call(minecraft, screen));
    }

    @Inject(method = "handlePlayerInfo", at = @At("TAIL"))
    private void polyplus$tabInfoUpdated(PlayerInfoS2CPacket packet, CallbackInfo ci) {
        PolyPlusBadge.tabLayoutDirty = true;
    }

    @Inject(method = "handleTeam", at = @At("TAIL"))
    private void polyplus$tabTeamChanged(TeamS2CPacket packet, CallbackInfo ci) {
        PolyPlusBadge.tabLayoutDirty = true;
    }
}
*///?}
