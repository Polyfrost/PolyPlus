package org.polyfrost.polyplus.mixin.client.cosmetics;

//? if > 1.8.9 {
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
//?} else {
/*import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.Map;
*///?}
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EntityRenderDispatcher.class)
public interface EntityRenderDispatcherAccessor {
    //? if = 1.8.9 {
    /*@Accessor("renderers")
    Map<Class<? extends Entity>, EntityRenderer<? extends Entity>> polyplus$renderers();
    *///?}
}
