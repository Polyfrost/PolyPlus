package org.polyfrost.polyplus.mixin.client.apollo;

//? if < 26.1 {
/*import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
//? if > 1.8.9 {
/^import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
^///?} else {
import net.minecraft.client.render.GameRenderer;
//?}

// The field of view the world is drawn with (sprinting, potions and zoom included), for projecting Apollo overlays onto
// the HUD.
@Mixin(GameRenderer.class)
public interface ApolloGameRendererInvoker {
    @Invoker("getFov")
    //? if >= 1.21.11 {
    /^float polyplus$getFov(Camera camera, float partialTick, boolean useFovSetting);
    ^///?} elif > 1.8.9 {
    /^double polyplus$getFov(Camera camera, float partialTick, boolean useFovSetting);
    ^///?} else {
    float polyplus$getFov(float tickDelta, boolean useFovSetting);
    //?}
}
*///?}
