package org.polyfrost.polyplus.mixin.compat.smoothloadingscreen;

//? if >= 26.2 {
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.WindowRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("smoothloadingscreen")
@Mixin(GuiRenderer.class)
public class MixinGuiRendererEmptyScissor {
    @Inject(method = "executeDraw", at = @At("HEAD"), cancellable = true)
    private void polyplus$skipEmptyScissor(@Coerce Object draw, @Coerce Object renderPass, CallbackInfo ci) {
        ScreenRectangle area = ((GuiRendererDrawAccessor) draw).polyplus$scissorArea();
        if (area == null) return;
        WindowRenderState window = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState;
        int scale = window.guiScale;
        double left = area.left() * scale;
        double top = area.top() * scale;
        double right = Math.min(area.right() * scale, window.width);
        double bottom = Math.min(area.bottom() * scale, window.height);
        if ((int) (right - left) <= 0 || (int) (bottom - top) <= 0) ci.cancel();
    }
}
//?}
