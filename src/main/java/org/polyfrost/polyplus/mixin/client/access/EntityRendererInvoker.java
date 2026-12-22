package org.polyfrost.polyplus.mixin.client.access;

//? if > 1.8.9 {
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
//?} else {
/*import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityRenderer.class)
public interface EntityRendererInvoker {
    //? if >= 1.21.4 {
    @Invoker("shouldShowName")
    boolean polyplus$showsName(Entity entity, double distanceToCameraSq);
    //?} elif > 1.8.9 {
    /*@Invoker("shouldShowName")
    boolean polyplus$showsName(Entity entity);
    *///?} else {
    /*@Invoker("shouldRenderNameTag")
    boolean polyplus$showsName(Entity entity);
    *///?}
}
