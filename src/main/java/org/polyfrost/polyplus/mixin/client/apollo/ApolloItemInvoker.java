package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.world.HitResult;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Item.class)
public interface ApolloItemInvoker {
    @Invoker("getUseTarget")
    HitResult polyplus$getUseTarget(World world, PlayerEntity player, boolean stopOnLiquid);
}
*///?}
