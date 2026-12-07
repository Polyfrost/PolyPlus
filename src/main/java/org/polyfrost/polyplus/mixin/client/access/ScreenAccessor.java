package org.polyfrost.polyplus.mixin.client.access;

//? if > 1.8.9 {
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
//? if >= 26.4-alpha {
/*import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.List;
*///?}

@Mixin(Screen.class)
public interface ScreenAccessor {
    @Invoker("addRenderableWidget")
    <T extends GuiEventListener & Renderable & NarratableEntry> T polyplusAddRenderableWidget(T widget);

    //? if >= 26.4-alpha {
    /*@Accessor("renderables")
    List<Renderable> polyplus$renderables();
    *///?} else {
    @Invoker("addRenderableOnly")
    <T extends Renderable> T polyplusAddRenderableOnly(T renderable);
    //?}
}
//?} else {
/*import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import java.util.List;

@Mixin(Screen.class)
public interface ScreenAccessor {
    @Accessor("buttons")
    List<ButtonWidget> polyplus$buttons();

    @Invoker("buttonClicked")
    void polyplus$buttonClicked(ButtonWidget button);
}
*///?}
