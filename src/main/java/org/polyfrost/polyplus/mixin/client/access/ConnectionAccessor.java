package org.polyfrost.polyplus.mixin.client.access;

import java.net.SocketAddress;
import net.minecraft.network.Connection;
//? if > 1.8.9
import net.minecraft.network.PacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Connection.class)
public interface ConnectionAccessor {
    @Accessor("address")
    void polyplus$setAddress(SocketAddress address);

    //? if > 1.8.9 {
    @Accessor("disconnectListener")
    PacketListener polyplus$getDisconnectListener();
    //?}
}
