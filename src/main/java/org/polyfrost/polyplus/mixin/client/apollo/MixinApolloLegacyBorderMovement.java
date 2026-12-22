package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;
import org.polyfrost.polyplus.client.apollo.ApolloBorders;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

// 1.8.9: Apollo borders block the player's own movement with collision walls, like Lunar Client.
@Mixin(Entity.class)
public abstract class MixinApolloLegacyBorderMovement {
    @WrapOperation(method = "move", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;getCollisions(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Box;)Ljava/util/List;"))
    private List<Box> polyplus$apolloBorderWalls(World world, Entity entity, Box query, Operation<List<Box>> original) {
        List<Box> collisions = original.call(world, entity, query);
        Entity self = (Entity) (Object) this;
        if (self != Minecraft.getInstance().player) return collisions;
        Box box = self.getShape().grown(Math.abs(self.velocityX), Math.abs(self.velocityY), Math.abs(self.velocityZ));
        double[] area = {box.minX, box.minZ, box.maxX, box.maxZ};
        for (double[] wall : ApolloBorders.INSTANCE.walls(self.x, self.z, self.velocityX, self.velocityZ, area, System.currentTimeMillis())) {
            Box wallBox = new Box(wall[0], Integer.MIN_VALUE, wall[1], wall[2], Integer.MAX_VALUE, wall[3]);
            if (wallBox.intersects(query)) collisions.add(wallBox);
        }
        return collisions;
    }
}
*///?}
