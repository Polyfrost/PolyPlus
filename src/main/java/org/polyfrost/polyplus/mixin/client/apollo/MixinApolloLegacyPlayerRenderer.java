package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.entity.PlayerRenderer;
import net.minecraft.world.entity.Entity;
import org.polyfrost.polyplus.client.apollo.ApolloNametags;
import org.polyfrost.polyplus.client.apollo.ApolloOverlayRenderer;
import org.polyfrost.polyplus.server.apollo.Nametag;
import org.polyfrost.lint.annotations.AllowInjector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

// 1.8.9: Apollo nametag override lines in place of the player's name, stacked upward through vanilla's nametag like on Lunar.
@Mixin(PlayerRenderer.class)
public class MixinApolloLegacyPlayerRenderer {
    // around MixinNameTagPlayer, so every line gets the nameplate and not only the first
    @AllowInjector.OriginalCall(reason = "Each line of the override is drawn as its own nametag")
    @WrapOperation(
        order = 1001,
        method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;DDDLjava/lang/String;FD)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;renderNameTag(Lnet/minecraft/world/entity/Entity;DDDLjava/lang/String;FD)V"
        )
    )
    private void polyplus$renderApolloLines(
        PlayerRenderer renderer,
        Entity entity,
        double x,
        double y,
        double z,
        String name,
        float scale,
        double distance,
        Operation<Void> original
    ) {
        Nametag.Override override = ApolloNametags.INSTANCE.override(entity.getUuid());
        if (override == null || override.getLinesJson().isEmpty()) {
            original.call(renderer, entity, x, y, z, name, scale, distance);
            return;
        }
        List<String> lines = override.getLinesJson();
        // same spacing vanilla puts between the below-name score and the name
        double step = 9.0F * 1.15F * scale;
        for (int i = lines.size() - 1; i >= 0; i--) {
            original.call(renderer, entity, x, y, z, ApolloOverlayRenderer.INSTANCE.parse(lines.get(i)), scale, distance);
            y += step;
        }
    }
}
*///?}
