package org.polyfrost.polyplus.mixin.compat.jade;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.polyfrost.polyplus.server.ServerIntegration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// Jade reads and saves whichever profile is active, so a profile is switched or copied with the player's values in place.
@Pseudo
@Mixin(targets = "snownee.jade.Jade", remap = false)
public class MixinJadeProfiles {
    @WrapMethod(method = {"useProfile", "saveProfile"}, require = 0, expect = 0)
    private static void polyplus$withUserValues(int index, Operation<Void> original) {
        ServerIntegration.overrides.withUserValues(() -> original.call(index));
    }
}
