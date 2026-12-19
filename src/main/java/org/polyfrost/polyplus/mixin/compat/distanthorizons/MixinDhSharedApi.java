package org.polyfrost.polyplus.mixin.compat.distanthorizons;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

//? if dh {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.seibel.distanthorizons.core.wrapperInterfaces.chunk.IChunkWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import org.polyfrost.polyplus.compat.distanthorizons.DhLobbyGuard;
*///?}

@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.api.internal.SharedApi", remap = false)
public abstract class MixinDhSharedApi {
    //? if dh {
    /*@WrapMethod(
            method = "applyChunkUpdate(Lcom/seibel/distanthorizons/core/wrapperInterfaces/chunk/IChunkWrapper;Lcom/seibel/distanthorizons/core/wrapperInterfaces/world/ILevelWrapper;Z)V",
            remap = false,
            require = 0,
            expect = 0
    )
    private void polyplus$ignoreLobbyChunks(IChunkWrapper chunk, ILevelWrapper level, boolean waitForLoadedWorld, Operation<Void> original) {
        if (!DhLobbyGuard.isLobby(level)) {
            original.call(chunk, level, waitForLoadedWorld);
        }
    }
    *///?}
}
