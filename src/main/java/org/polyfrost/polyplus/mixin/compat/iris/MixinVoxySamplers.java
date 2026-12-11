package org.polyfrost.polyplus.mixin.compat.iris;

import org.polyfrost.polyplus.compat.iris.IrisLobbyVoxy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.IntSupplier;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.iris.VoxySamplers", remap = false)
public abstract class MixinVoxySamplers {
    @ModifyArg(
        method = "addSamplers",
        at = @At(value = "INVOKE", target = "Lnet/irisshaders/iris/gl/sampler/SamplerHolder;addDynamicSampler(Lnet/irisshaders/iris/gl/texture/TextureType;Ljava/util/function/IntSupplier;Ljava/util/function/Supplier;[Ljava/lang/String;)Z", remap = false),
        index = 1,
        remap = false,
        require = 0,
        expect = 0
    )
    private static IntSupplier polyplus$lobbyDepth(IntSupplier texture) {
        return IrisLobbyVoxy.depth(texture);
    }
}
