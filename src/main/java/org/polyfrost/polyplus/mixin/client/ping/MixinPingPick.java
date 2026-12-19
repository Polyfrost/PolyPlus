package org.polyfrost.polyplus.mixin.client.ping;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Minecraft;
import org.polyfrost.polyplus.client.apollo.ApolloMarkerRenderer;
import org.polyfrost.polyplus.client.ping.PingInput;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Minecraft.class)
public class MixinPingPick {
    //? if >= 26.1 {
    @WrapMethod(method = "pickBlockOrEntity")
    //?} elif > 1.8.9 {
    /*@WrapMethod(method = "pickBlock")
    *///?} else {
    /*@WrapMethod(method = "doPick")
    *///?}
    private void polyplus$yieldToMarkerOrPing(Operation<Void> original) {
        if (!ApolloMarkerRenderer.removeHovered() && !PingInput.takesPickBlock()) original.call();
    }
}
