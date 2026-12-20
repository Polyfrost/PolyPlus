package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import org.polyfrost.polyplus.client.apollo.ApolloBorders;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.8.9: Apollo borders the server marked no-entry or no-exit stop the player's own movement at the wall.
@Mixin(Entity.class)
public abstract class MixinApolloLegacyBorderMovement {
    @Unique
    private static boolean polyplus$clamped;

    @Inject(method = "move", at = @At("HEAD"), cancellable = true)
    private void polyplus$apolloBorderMovement(double dx, double dy, double dz, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (polyplus$clamped || self != Minecraft.getInstance().player) return;
        double[] clamped = ApolloBorders.INSTANCE.clampMove(self.x, self.z, dx, dz, System.currentTimeMillis());
        if (clamped == null) return;
        ci.cancel();
        polyplus$clamped = true;
        try {
            self.move(clamped[0], dy, clamped[1]);
        } finally {
            polyplus$clamped = false;
        }
    }

    // Blocks can turn a move that went around a border into one that ends inside it
    @Inject(method = "move", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;setPositionFromShape()V", ordinal = 1))
    private void polyplus$apolloBorderCollision(double dx, double dy, double dz, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (self != Minecraft.getInstance().player) return;
        Box shape = self.getShape();
        double x = (shape.minX + shape.maxX) / 2;
        double z = (shape.minZ + shape.maxZ) / 2;
        if (ApolloBorders.INSTANCE.forbidden(self.x, self.z, x, z, System.currentTimeMillis())) {
            self.setShape(shape.moved(self.x - x, 0, self.z - z));
        }
    }
}
*///?}
