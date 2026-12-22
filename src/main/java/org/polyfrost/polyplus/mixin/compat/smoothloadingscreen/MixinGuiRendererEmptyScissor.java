package org.polyfrost.polyplus.mixin.compat.smoothloadingscreen;

//? if >= 26.2 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.WindowRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
//? if >= 26.3 {
import com.mojang.renderpearl.api.commands.RenderPass;
//?} else
//import com.mojang.blaze3d.systems.RenderPass;

@IfModLoaded("smoothloadingscreen")
@Mixin(GuiRenderer.class)
public class MixinGuiRendererEmptyScissor {
    @WrapMethod(method = "executeDraw")
    private void polyplus$inline$skipEmptyScissor(GuiRenderer.Draw draw, RenderPass renderPass, Operation<Void> original) {
        if (!polyplus$emptyScissor(draw.scissorArea())) original.call(draw, renderPass);
    }

    @Unique
    private static boolean polyplus$emptyScissor(@Nullable ScreenRectangle area) {
        if (area == null) return false;
        WindowRenderState window = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState;
        int scale = window.guiScale;
        double left = area.left() * scale;
        double top = area.top() * scale;
        double right = Math.min(area.right() * scale, window.width);
        double bottom = Math.min(area.bottom() * scale, window.height);
        return (int) (right - left) <= 0 || (int) (bottom - top) <= 0;
    }
}
//?}
