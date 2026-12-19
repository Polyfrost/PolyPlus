package org.polyfrost.polyplus.mixin.compat.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import net.minecraft.client.Minecraft;
import org.polyfrost.polyplus.api.lobby.LobbyApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager", remap = false)
public class MixinRenderSectionManager {
    @WrapMethod(method = "getSearchDistance", remap = false, require = 0, expect = 0)
    private float polyplus$searchWholeLobby(Operation<Float> original) {
        if (LobbyApi.isRendering()) return Minecraft.getInstance().options.getEffectiveRenderDistance() * 16f;
        return original.call();
    }
}
