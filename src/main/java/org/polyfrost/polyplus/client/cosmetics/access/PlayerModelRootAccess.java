package org.polyfrost.polyplus.client.cosmetics.access;

//? if > 1.8.9 {
import net.minecraft.client.model.geom.ModelPart;

public interface PlayerModelRootAccess {
    default ModelPart polyplus$root() {
        throw new AssertionError("implemented by a mixin");
    }
}
//?} else {
/*import net.minecraft.client.render.model.ModelPart;

public interface PlayerModelRootAccess {
    default ModelPart polyplus$root() {
        throw new AssertionError("implemented by a mixin");
    }

    default void polyplus$resetPart(ModelPart part) {
        throw new AssertionError("implemented by a mixin");
    }

    default void polyplus$copyRest(ModelPart part, float[] out) {
        throw new AssertionError("implemented by a mixin");
    }

    default void polyplus$markPosed() {
        throw new AssertionError("implemented by a mixin");
    }

    default void polyplus$resetPose() {
        throw new AssertionError("implemented by a mixin");
    }
}
*///?}
