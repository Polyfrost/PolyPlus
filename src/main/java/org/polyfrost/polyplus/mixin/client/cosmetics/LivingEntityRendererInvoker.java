package org.polyfrost.polyplus.mixin.client.cosmetics;

//? if > 1.8.9 {
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import java.util.List;

@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererInvoker {
    @SuppressWarnings("UnusedReturnValue")
    @Invoker("addLayer")
    boolean polyplus$invokeAddLayer(RenderLayer<?, ?> layer);

    @Accessor("layers")
    List<RenderLayer<?, ?>> polyplus$layers();
}
//?} else {
/*import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.layer.EntityRenderLayer;
import net.minecraft.entity.living.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import java.util.List;

@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererInvoker {
    @SuppressWarnings("UnusedReturnValue")
    @Invoker("addLayer")
    boolean polyplus$invokeAddLayer(EntityRenderLayer<?> layer);

    @Accessor("layers")
    List<EntityRenderLayer<?>> polyplus$layers();

    @Invoker("setupOverlayColor")
    boolean polyplus$setupOverlayColor(LivingEntity entity, float tickDelta, boolean alwaysRender);

    @Invoker("tearDownOverlayColor")
    void polyplus$tearDownOverlayColor();
}
*///?}
