package org.polyfrost.polyplus.mixin.client.access;

//? if > 1.8.9 && < 26.3 {
/*import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
    @Accessor("xpos")
    void polyplus$setXpos(double xpos);

    @Accessor("ypos")
    void polyplus$setYpos(double ypos);
}
*///?}
