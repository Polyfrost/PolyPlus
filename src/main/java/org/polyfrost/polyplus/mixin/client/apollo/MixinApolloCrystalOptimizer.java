package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import org.polyfrost.polyplus.client.apollo.ApolloCrystals;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;

/** Apollo `crystal-optimizer` server rule, see {@link ApolloCrystals}. */
@Mixin(MultiPlayerGameMode.class)
public class MixinApolloCrystalOptimizer {
    @WrapMethod(method = "attack")
    private void polyplus$apolloCrystalOptimizer(Player player, Entity target, Operation<Void> original) {
        if (ApolloServerRules.getCrystalOptimizer() && !player.isSpectator() && target instanceof EndCrystal crystal) {
            if (!ApolloCrystals.damages(player)) return;
            crystal.discard();
        }
        original.call(player, target);
    }
}
//?}
