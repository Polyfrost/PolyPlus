package org.polyfrost.polyplus.mixin.compat.smoothloadingscreen;

//? if >= 26.2 {
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@IfModLoaded("smoothloadingscreen")
@Mixin(targets = "net.minecraft.client.gui.render.GuiRenderer$Draw")
public interface GuiRendererDrawAccessor {
    @Accessor("scissorArea")
    ScreenRectangle polyplus$scissorArea();
}
//?}
