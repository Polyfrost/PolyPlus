package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.render.world.WorldRenderer;
import net.minecraft.client.twitch.TwitchStream;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

// 1.8.9: Apollo server rules that live in Minecraft's key handling: disable-chunk-reloading blocks F3+A, and
// disable-broadcasting (a 1.8-only rule) keeps the stream key from starting a Twitch broadcast.
@Mixin(Minecraft.class)
public class MixinApolloLegacyRules {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/world/WorldRenderer;reload()V"))
    private void polyplus$apolloChunkReload(WorldRenderer renderer, Operation<Void> original) {
        if (!ApolloServerRules.getDisableChunkReloading()) original.call(renderer);
    }

    @WrapOperation(method = "handleGuiKeyBindings", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/twitch/TwitchStream;isReadyToBroadcast()Z"))
    private boolean polyplus$apolloBroadcasting(TwitchStream stream, Operation<Boolean> original) {
        return !ApolloServerRules.getDisableBroadcasting() && original.call(stream);
    }
}
*///?}
