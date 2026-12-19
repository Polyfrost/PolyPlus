package org.polyfrost.polyplus.mixin.compat.fullbright;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import org.polyfrost.polyplus.api.lobby.LobbyApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "org.polyfrost.fullbright.legacy.LegacyLight", remap = false)
public class MixinLegacyLight {
    @ModifyReturnValue(method = {"shouldBrighten", "shouldBrightenOnClient"}, at = @At("RETURN"), remap = false, require = 0, expect = 0)
    private static boolean polyplus$keepLobbyLighting(boolean original) {
        return original && !polyplus$outsideWorld();
    }

    @Unique
    private static boolean polyplus$outsideWorld() {
        return LobbyApi.isRendering() || LobbyApi.isBuilding() || Minecraft.getInstance().level == null;
    }
}
*///?}
