package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import org.polyfrost.polyplus.client.apollo.ApolloBorders;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

// 1.8.9: Apollo borders block the player's own movement with collision walls, like Lunar Client.
@Mixin(Entity.class)
public abstract class MixinApolloLegacyBorderMovement {
    // entities are matched by identity
    @SuppressWarnings("ReferenceEquality")
    @WrapOperation(method = "move", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;getCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<AABB> polyplus$apolloBorderWalls(Level world, Entity entity, AABB query, Operation<List<AABB>> original) {
        List<AABB> collisions = original.call(world, entity, query);
        Entity self = (Entity) (Object) this;
        if (self != Minecraft.getInstance().player) return collisions;
        AABB box = self.getBoundingBox().grown(Math.abs(self.velocityX), Math.abs(self.velocityY), Math.abs(self.velocityZ));
        double[] area = {box.minX, box.minZ, box.maxX, box.maxZ};
        for (double[] wall : ApolloBorders.INSTANCE.walls(self.x, self.z, self.velocityX, self.velocityZ, area, System.currentTimeMillis())) {
            AABB wallBox = new AABB(wall[0], Integer.MIN_VALUE, wall[1], wall[2], Integer.MAX_VALUE, wall[3]);
            if (wallBox.intersects(query)) collisions.add(wallBox);
        }
        return collisions;
    }
}
*///?}
