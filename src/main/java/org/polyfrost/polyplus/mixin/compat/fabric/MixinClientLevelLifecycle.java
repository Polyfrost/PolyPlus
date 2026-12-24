package org.polyfrost.polyplus.mixin.compat.fabric;

//? if >= 26.1 {
import com.bawnorton.mixinsquared.TargetHandler;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.polyfrost.polyplus.api.lobby.LobbyApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ClientLevel.class, priority = 1500)
public class MixinClientLevelLifecycle {
    @Unique
    private static final Logger POLYPLUS$LOGGER = LogManager.getLogger("PolyPlus/Lobby");

    @Unique
    private boolean polyplus$tickFailureLogged;

    // listeners can assume a joined world, which the lobby level is not
    @TargetHandler(mixin = "net.fabricmc.fabric.mixin.event.lifecycle.client.ClientLevelMixin", name = "endLevelTick")
    @WrapOperation(
        method = "@MixinSquared:Handler",
        at = @At(
            value = "INVOKE",
            target = "Lnet/fabricmc/fabric/api/client/event/lifecycle/v1/ClientTickEvents$EndLevelTick;onEndTick(Lnet/minecraft/client/multiplayer/ClientLevel;)V"
        ),
        require = 0,
        expect = 0
    )
    private void polyplus$keepLobbyAlive(ClientTickEvents.EndLevelTick listeners, ClientLevel level, Operation<Void> original) {
        if (!LobbyApi.isLobbyLevel(level)) {
            original.call(listeners, level);
            return;
        }
        try {
            original.call(listeners, level);
        } catch (Throwable error) {
            if (error instanceof VirtualMachineError && !(error instanceof StackOverflowError)) throw error;
            if (polyplus$tickFailureLogged) return;
            polyplus$tickFailureLogged = true;
            POLYPLUS$LOGGER.error("Another mod's world tick listener failed in the lobby", error);
        }
    }
}
//?}
