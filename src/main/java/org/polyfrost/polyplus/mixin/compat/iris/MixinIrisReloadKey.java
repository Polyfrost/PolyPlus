package org.polyfrost.polyplus.mixin.compat.iris;

//? if >= 26.2 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.input.KeyEvent;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Apollo `disable-chunk-reloading` server rule: F3 with Iris' reload key does nothing while the rule is on. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.Iris", remap = false)
public class MixinIrisReloadKey {
    @WrapMethod(method = "handleDebugKeys", require = 0, expect = 0)
    private static boolean polyplus$apolloShaderReload(KeyEvent event, Operation<Boolean> original) {
        return !ApolloServerRules.getDisableChunkReloading() && original.call(event);
    }
}
//?}
