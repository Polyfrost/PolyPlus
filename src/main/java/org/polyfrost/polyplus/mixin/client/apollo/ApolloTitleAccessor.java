package org.polyfrost.polyplus.mixin.client.apollo;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

//? if >= 26.2 {
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
//?} elif > 1.8.9 {
/*import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
*///?} else {
/*import net.minecraft.client.gui.GameGui;
*///?}

/** The title on screen; null (empty on 1.8.9) once vanilla has faded it out. */
//? if >= 26.2 {
@Mixin(Hud.class)
//?} elif > 1.8.9 {
/*@Mixin(Gui.class)
*///?} else {
/*@Mixin(GameGui.class)
*///?}
public interface ApolloTitleAccessor {
    @Accessor("title")
    //? if > 1.8.9 {
    Component polyplus$title();
    //?} else {
    /*String polyplus$title();
    *///?}

    /** Ticks left until vanilla drops the title and subtitle, 0 when none shows. */
    @Accessor("titleTime")
    int polyplus$titleTime();
}
