package org.polyfrost.polyplus.mixin.client.access;

//? if > 1.8.9 {
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
//? if >= 26.4-alpha
//import java.util.List;

@Mixin(Tooltip.class)
public interface SettingsTooltipAccessor {
    //? if >= 26.4-alpha {
    /*@Accessor("messages")
    List<Component> polyplus$messages();
    *///?} else {
    @Accessor("message")
    Component polyplus$message();
    //?}
}
//?}
