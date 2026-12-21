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

/** The lines on screen; null (empty on 1.8.9) once vanilla has faded them out. */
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

    @Accessor("subtitle")
    Component polyplus$subtitle();
    //?} else {
    /*String polyplus$title();

    @Accessor("subtitle")
    String polyplus$subtitle();
    *///?}

    /** Ticks left until vanilla drops the title and subtitle, 0 when none shows. */
    @Accessor("titleTime")
    int polyplus$titleTime();

    @Accessor("titleTime")
    void polyplus$setTitleTime(int ticks);
}
