package org.polyfrost.polyplus.mixin.compat.jade;

//? if jade && >= 1.21.10 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.polyfrost.polyplus.server.ServerIntegration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import snownee.jade.api.config.IWailaConfig;

// Turning profiles off makes Jade's main config the active one again.
@Pseudo
@Mixin(targets = "snownee.jade.impl.config.WailaConfig$Root", remap = false)
public class MixinJadeRootConfig {
    @WrapMethod(method = "setEnableProfiles", require = 0, expect = 0)
    private void polyplus$withUserValues(boolean enabled, Operation<Void> original) {
        boolean active = ServerIntegration.overrides.isActive();
        ServerIntegration.overrides.withUserValues(() -> {
            original.call(enabled);
            // Jade only saves this on Done. After a crash before that, the journal would restore into the other config.
            if (active) IWailaConfig.get().save();
        });
    }
}
//?}
