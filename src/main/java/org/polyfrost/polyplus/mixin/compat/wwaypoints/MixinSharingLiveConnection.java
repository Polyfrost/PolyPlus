package org.polyfrost.polyplus.mixin.compat.wwaypoints;

import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.wwaypoints.client.sharing.SharingAuthService;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// the backend connection only matters to users with Patreon-powered waypoint sharing
@Pseudo
@IfModLoaded(value = "wwaypoints")
@Mixin(targets = "com.wwaypoints.client.sharing.SharingLiveConnection", remap = false)
public class MixinSharingLiveConnection {
    @WrapMethod(method = "announceConnected", remap = false)
    private void polyplus$skipConnectedToastWithoutSharing(boolean recovered, Operation<Void> original) {
        if (SharingAuthService.get().snapshot().paid()) original.call(recovered);
    }

    @WrapMethod(method = {"announceDropped", "announceExhausted"}, remap = false)
    private void polyplus$skipToastWithoutSharing(Operation<Void> original) {
        if (SharingAuthService.get().snapshot().paid()) original.call();
    }
}
