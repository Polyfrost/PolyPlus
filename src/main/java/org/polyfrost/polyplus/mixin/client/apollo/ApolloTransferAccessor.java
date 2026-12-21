package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether vanilla opened this login for a transfer. */
@Mixin(ClientHandshakePacketListenerImpl.class)
public interface ApolloTransferAccessor {
    @Accessor("wasTransferredTo")
    boolean polyplus$wasTransferredTo();
}
//?}
