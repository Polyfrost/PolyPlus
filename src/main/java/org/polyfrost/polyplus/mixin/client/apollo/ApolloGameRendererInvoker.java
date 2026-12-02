package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

// 1.8.9: the field of view the world is drawn with (sprinting, potions and zoom included), for projecting Apollo
// overlays onto the HUD.
@Mixin(GameRenderer.class)
public interface ApolloGameRendererInvoker {
    @Invoker("getFov")
    float polyplus$getFov(float tickDelta, boolean useFovSetting);
}
*///?}
