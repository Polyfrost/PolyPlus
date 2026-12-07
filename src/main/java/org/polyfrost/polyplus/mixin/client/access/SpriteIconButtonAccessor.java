package org.polyfrost.polyplus.mixin.client.access;

//? if > 1.8.9 {
import net.minecraft.client.gui.components.SpriteIconButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

//? if >= 26.4-alpha {
/*import net.minecraft.client.gui.components.ScaledWidgetSprites;
*///?} elif >= 1.21.9 {
import net.minecraft.client.gui.components.WidgetSprites;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}

@Mixin(SpriteIconButton.class)
public interface SpriteIconButtonAccessor {
    //? if >= 26.4-alpha {
    /*@Accessor("sprite")
    ScaledWidgetSprites polyplus$sprite();
    *///?} elif >= 1.21.9 {
    @Accessor("sprite")
    WidgetSprites polyplus$sprite();
    //?} else {
    /*@Accessor("sprite")
    ResourceLocation polyplus$sprite();
    *///?}

    // 26.4 keeps the sprite size in ScaledWidgetSprites
    //? if < 26.4-alpha {
    @Accessor("spriteWidth")
    int polyplus$spriteWidth();

    @Accessor("spriteHeight")
    int polyplus$spriteHeight();
    //?}
}
//?}
