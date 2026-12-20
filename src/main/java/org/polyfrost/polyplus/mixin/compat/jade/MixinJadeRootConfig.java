package org.polyfrost.polyplus.mixin.compat.jade;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.polyfrost.polyplus.server.ServerIntegration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// Turning profiles off makes Jade's main config the active one again.
@Pseudo
@Mixin(targets = "snownee.jade.impl.config.WailaConfig$Root", remap = false)
public class MixinJadeRootConfig {
    @WrapMethod(method = "setEnableProfiles", require = 0, expect = 0)
    private void polyplus$withUserValues(boolean enabled, Operation<Void> original) {
        ServerIntegration.overrides.withUserValues(() -> original.call(enabled));
    }
}
