package org.polyfrost.polyplus.mixin.client.apollo;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

//? if > 1.8.9 {
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
//?} else {
/*import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.world.HitResult;
import net.minecraft.world.World;
*///?}

/** Vanilla's own ray for what an item like a bucket is used on. */
@Mixin(Item.class)
public interface ApolloItemInvoker {
    //? if > 1.8.9 {
    @Invoker("getPlayerPOVHitResult")
    static BlockHitResult polyplus$getPlayerPOVHitResult(Level level, Player player, ClipContext.Fluid fluid) {
        throw new AssertionError();
    }
    //?} else {
    /*@Invoker("getUseTarget")
    HitResult polyplus$getUseTarget(World world, PlayerEntity player, boolean stopOnLiquid);
    *///?}
}
