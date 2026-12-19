package org.polyfrost.polyplus.mixin.compat.essential;

import org.polyfrost.lint.annotations.AllowInjector;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;
import java.util.List;
import java.util.function.BiConsumer;

@Pseudo
@Mixin(targets = "gg.essential.partnermod.EssentialPartner", remap = false)
public class MixinEssentialPartner {
    @AllowInjector.OriginalCall(reason = "Skipping the partner ad button is the whole point")
    @WrapMethod(method = "createButton", remap = false, require = 0, expect = 0)
    private void polyplus$noAdButton(@Coerce Object screen, List<?> widgets, BiConsumer<?, ?> adder, Operation<Void> original) {
    }
}
