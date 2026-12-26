package org.polyfrost.polyplus.mixin.compat.sereneseasons;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "sereneseasons.season.SeasonColorHandlers", remap = false)
public class MixinSeasonColorHandlers {
    @WrapOperation(method = "resolveColors", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;level:Lnet/minecraft/client/multiplayer/ClientLevel;", remap = true), remap = false, require = 0, expect = 0)
    private static @Nullable ClientLevel polyplus$noLobbySeason(Minecraft minecraft, Operation<ClientLevel> original) {
        return LobbyScene.ownsTerrain() ? null : original.call(minecraft);
    }
}
//?}
