package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import net.minecraft.client.gui.Font;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.client.PolyPlusBadge;
import org.polyfrost.polyplus.client.emoji.EmojiFont;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Font.class)
public abstract class MixinEmojiTextRenderer {
    @Shadow private float x;
    @Shadow private float y;
    @Shadow private float a;

    @Unique private boolean polyplus$shadowLayer;

    @Inject(method = "drawLayer(Ljava/lang/String;Z)V", at = @At("HEAD"))
    private void polyplus$trackShadow(String text, boolean shadow, CallbackInfo ci) {
        polyplus$shadowLayer = shadow;
    }

    @WrapMethod(method = "drawGlyph")
    private float polyplus$drawEmoji(char chr, boolean italic, Operation<Float> original) {
        if (chr == PolyPlusBadge.LEGACY_CHAR) {
            if (!polyplus$shadowLayer) PolyPlusBadge.drawInline(x, y, a);
            return (float) PolyPlusBadge.LEGACY_CHAR_ADVANCE;
        }
        if (chr == PolyPlusBadge.LEGACY_GAP) {
            return (float) PolyPlusBadge.LEGACY_GAP_ADVANCE;
        }
        int index = EmojiFont.legacyIndex(chr);
        if (index < 0) return original.call(chr, italic);
        if (!polyplus$shadowLayer) EmojiFont.drawLegacy(index, x, y, a);
        return EmojiFont.LEGACY_ADVANCE;
    }

    @WrapMethod(method = "getWidth(C)I")
    private int polyplus$emojiWidth(char chr, Operation<Integer> original) {
        if (chr == PolyPlusBadge.LEGACY_CHAR) return PolyPlusBadge.LEGACY_CHAR_ADVANCE;
        else if (chr == PolyPlusBadge.LEGACY_GAP) return PolyPlusBadge.LEGACY_GAP_ADVANCE;
        else if (EmojiFont.legacyIndex(chr) >= 0) return (int) EmojiFont.LEGACY_ADVANCE;
        return original.call(chr);
    }
}
*///?}
