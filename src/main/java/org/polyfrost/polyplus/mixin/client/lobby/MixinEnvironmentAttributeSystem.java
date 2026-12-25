package org.polyfrost.polyplus.mixin.client.lobby;

//? if >= 1.21.11 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.SpatialAttributeInterpolator;
import net.minecraft.world.phys.Vec3;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.polyfrost.polyplus.client.lobby.LobbySky;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnvironmentAttributeSystem.class)
public class MixinEnvironmentAttributeSystem {
    @ModifyReturnValue(method = "getValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/attribute/SpatialAttributeInterpolator;)Ljava/lang/Object;", at = @At("RETURN"))
    private @Nullable Object polyplus$livingSky(@Nullable Object original, EnvironmentAttribute<?> attribute) {
        return LobbyScene.terrainActive() ? LobbySky.adjust(attribute, original) : original;
    }
}
//?}
