package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.render.entity.layer.SheepFurLayer;
import net.minecraft.entity.living.mob.passive.animal.SheepEntity;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// 1.8.9: the Apollo entity module's rainbow sheep, which vanilla draws for a sheep named "jeb_".
@Mixin(SheepFurLayer.class)
public class MixinApolloLegacySheep {
    @Redirect(method = "render(Lnet/minecraft/entity/living/mob/passive/animal/SheepEntity;FFFFFFF)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/living/mob/passive/animal/SheepEntity;hasCustomName()Z"))
    private boolean polyplus$apolloRainbowNamed(SheepEntity sheep) {
        return polyplus$rainbow(sheep) || sheep.hasCustomName();
    }

    @Redirect(method = "render(Lnet/minecraft/entity/living/mob/passive/animal/SheepEntity;FFFFFFF)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/living/mob/passive/animal/SheepEntity;getCustomName()Ljava/lang/String;"))
    private String polyplus$apolloRainbowName(SheepEntity sheep) {
        return polyplus$rainbow(sheep) ? "jeb_" : sheep.getCustomName();
    }

    private static boolean polyplus$rainbow(SheepEntity sheep) {
        return ApolloEntityEffects.isRainbowSheep(sheep.getNetworkId(), sheep.getUuid());
    }
}
*///?}
