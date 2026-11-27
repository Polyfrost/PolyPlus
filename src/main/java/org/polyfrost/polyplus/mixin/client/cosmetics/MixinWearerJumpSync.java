package org.polyfrost.polyplus.mixin.client.cosmetics;

//? if >= 1.21.4 {
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import org.polyfrost.polyplus.client.cosmetics.render.WearerJumps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class MixinWearerJumpSync {
    @Unique
    //? if >= 1.21.10 {
    private static final String POLYPLUS_SAME_THREAD = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V";
    //?} else {
    /*private static final String POLYPLUS_SAME_THREAD = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/util/thread/BlockableEventLoop;)V";
    *///?}

    @Inject(
        method = "handleEntityPositionSync",
        at = @At(value = "INVOKE", target = POLYPLUS_SAME_THREAD, shift = At.Shift.AFTER)
    )
    private void polyplus$positionSyncBreaksRings(ClientboundEntityPositionSyncPacket packet, CallbackInfo ci) {
        WearerJumps.entitySynced(packet);
    }
}
//?}
