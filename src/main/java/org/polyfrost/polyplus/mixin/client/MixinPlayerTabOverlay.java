package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import org.polyfrost.polyplus.client.PolyPlusBadge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?}

//? if < 26.1 {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}

@Mixin(value = PlayerTabOverlay.class, priority = 1500)
public class MixinPlayerTabOverlay {
    @WrapOperation(
            //? if >= 26.1 {
            //~ if >= 26.4 'extractRenderState' -> 'extractContents'
            method = "extractContents",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"
            )
            //?} elif >= 1.21.8 {
            /*method = "render",
            at = @At(
                value = "INVOKE",
                target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"
            )
            *///?} else {
            /*method = "render",
            at = @At(
                value = "INVOKE",
                target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)I"
            )
            *///?}
    )
    //? if >= 26.1 {
    private void polyplus$tabBadge(
            GuiGraphicsExtractor graphics,
            Font font,
            Component name,
            int x,
            int y,
            int color,
            Operation<Void> original,
            @Local PlayerInfo info
    ) {
        int offset = 0;
        if (polyplus$badged(info)) {
            if (font.width(name) + PolyPlusBadge.BADGE_ADVANCE <= polyplus$nameColumn) {
                PolyPlusBadge.blitTab(graphics, x, y);
                offset = PolyPlusBadge.BADGE_ADVANCE;
            } else PolyPlusBadge.blitTabHead(graphics, x - PolyPlusBadge.TAB_HEAD_ADVANCE, y);
        }
        original.call(graphics, font, name, x + offset, y, color);
    }
    //?} elif >= 1.21.8 {
    /*private void polyplus$tabBadge(
        GuiGraphics graphics,
        Font font,
        Component name,
        int x,
        int y,
        int color,
        Operation<Void> original,
        @Local PlayerInfo info
    ) {
        int offset = 0;
        if (polyplus$badged(info)) {
            if (font.width(name) + PolyPlusBadge.BADGE_ADVANCE <= polyplus$nameColumn) {
                PolyPlusBadge.blitTab(graphics, x, y);
                offset = PolyPlusBadge.BADGE_ADVANCE;
            } else PolyPlusBadge.blitTabHead(graphics, x - PolyPlusBadge.TAB_HEAD_ADVANCE, y);
        }
        original.call(graphics, font, name, x + offset, y, color);
    }
    *///?} else {
    /*private int polyplus$tabBadge(
        GuiGraphics graphics,
        Font font,
        Component name,
        int x,
        int y,
        int color,
        Operation<Integer> original,
        @Local PlayerInfo info
    ) {
        int offset = 0;
        if (polyplus$badged(info)) {
            if (font.width(name) + PolyPlusBadge.BADGE_ADVANCE <= polyplus$nameColumn) {
                PolyPlusBadge.blitTab(graphics, x, y);
                offset = PolyPlusBadge.BADGE_ADVANCE;
            } else PolyPlusBadge.blitTabHead(graphics, x - PolyPlusBadge.TAB_HEAD_ADVANCE, y);
        }
        return original.call(graphics, font, name, x + offset, y, color);
    }
    *///?}

    @WrapOperation(
            //? if >= 26.1 {
            //~ if >= 26.4 'extractRenderState' -> 'extractContents'
            method = "extractContents",
            //?} else {
            /*method = "render",
            *///?}
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/Font;width(Lnet/minecraft/network/chat/FormattedText;)I",
                    ordinal = 0
            )
    )
    private int polyplus$tabBadgeWidth(Font font, FormattedText text, Operation<Integer> original, @Local PlayerInfo info) {
        int width = original.call(font, text);
        if (PolyPlusBadge.tabLayoutDirty && !polyplus$foundGlyphs && info != null) polyplus$foundGlyphs = PolyPlusBadge.hasServerGlyphs(info);
        if (polyplus$badged(info)) polyplus$badgedNameWidth = Math.max(polyplus$badgedNameWidth, width + PolyPlusBadge.BADGE_ADVANCE);
        return width;
    }

    @ModifyVariable(
            //? if >= 26.1 {
            //~ if >= 26.4 'extractRenderState' -> 'extractContents'
            method = "extractContents",
            //?} else {
            /*method = "render",
            *///?}
            at = @At("STORE"),
            ordinal = 0
    )
    private boolean polyplus$widenForBadge(boolean showHead, @Local(ordinal = 2) LocalIntRef maxNameWidth) {
        if (PolyPlusBadge.tabLayoutDirty) {
            polyplus$serverLayout = polyplus$foundGlyphs;
            polyplus$foundGlyphs = false;
            PolyPlusBadge.tabLayoutDirty = false;
        }
        polyplus$vanillaNameWidth = maxNameWidth.get();
        // boards drawn with custom glyphs are aligned to vanilla's column width
        if (!showHead || !polyplus$serverLayout) maxNameWidth.set(Math.max(maxNameWidth.get(), polyplus$badgedNameWidth));
        polyplus$badgedNameWidth = 0;
        return showHead;
    }

    @ModifyVariable(
            //? if >= 26.1 {
            //~ if >= 26.4 'extractRenderState' -> 'extractContents'
            method = "extractContents",
            //?} else {
            /*method = "render",
            *///?}
            at = @At("STORE"),
            ordinal = 8
    )
    private int polyplus$measureNameColumn(int columnWidth, @Local(ordinal = 7) int scoreWidth, @Local(ordinal = 0) boolean showHead, @Local(ordinal = 2) LocalIntRef maxNameWidth) {
        // scores are placed after the widest name, so undo the widening a screen capped column has no room for
        int overflow = (showHead ? PolyPlusBadge.TAB_HEAD_ADVANCE : 0) + maxNameWidth.get() + scoreWidth + 13 - columnWidth;
        if (overflow > 0) maxNameWidth.set(Math.max(polyplus$vanillaNameWidth, maxNameWidth.get() - overflow));
        // the column is vanilla's width here, so the badge may not fit
        polyplus$nameColumn = showHead && polyplus$serverLayout ? columnWidth - scoreWidth - PolyPlusBadge.TAB_HEAD_ADVANCE - 13 : Integer.MAX_VALUE;
        return columnWidth;
    }

    @Unique
    private boolean polyplus$foundGlyphs;

    @Unique
    private boolean polyplus$serverLayout;

    @Unique
    private int polyplus$vanillaNameWidth;

    @Unique
    private int polyplus$badgedNameWidth;

    @Unique
    private int polyplus$nameColumn;

    @Unique
    private static boolean polyplus$badged(PlayerInfo info) {
        return info != null && PolyPlusBadge.shouldBadgeTab(info);
    }
}
//?} else {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import java.util.Arrays;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.gui.Font;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Objective;
import org.polyfrost.polyplus.client.PolyPlusBadge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = PlayerTabOverlay.class, priority = 1500)
public class MixinPlayerTabOverlay {
    @WrapOperation(
        method = "render",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;width(Ljava/lang/String;)I", ordinal = 0)
    )
    private int polyplus$tabBadgeWidth(Font font, String text, Operation<Integer> original, @Local PlayerInfo info) {
        int width = original.call(font, text);
        // every online player is measured, but only the first 80 are drawn
        if (polyplus$measuredRows++ >= 80) return width;
        if (PolyPlusBadge.tabLayoutDirty && !polyplus$foundGlyphs && info != null) polyplus$foundGlyphs = PolyPlusBadge.hasServerGlyphs(info);
        if (polyplus$badged(info)) polyplus$badgedNameWidth = Math.max(polyplus$badgedNameWidth, width + PolyPlusBadge.BADGE_ADVANCE);
        return width;
    }

    @ModifyVariable(method = "render", at = @At("STORE"), ordinal = 0)
    private boolean polyplus$widenForBadge(boolean showHead, @Local(ordinal = 1) LocalIntRef maxNameWidth) {
        if (PolyPlusBadge.tabLayoutDirty) {
            polyplus$serverLayout = polyplus$foundGlyphs;
            polyplus$foundGlyphs = false;
            PolyPlusBadge.tabLayoutDirty = false;
        }
        polyplus$vanillaNameWidth = maxNameWidth.get();
        // boards drawn with custom glyphs are aligned to vanilla's column width
        if (!showHead || !polyplus$serverLayout) maxNameWidth.set(Math.max(maxNameWidth.get(), polyplus$badgedNameWidth));
        polyplus$badgedNameWidth = 0;
        polyplus$measuredRows = 0;
        return showHead;
    }

    @ModifyVariable(method = "render", at = @At("STORE"), ordinal = 7)
    private int polyplus$measureNameColumn(int columnWidth, @Local(ordinal = 6) int scoreWidth, @Local(ordinal = 0) boolean showHead, @Local(ordinal = 1) LocalIntRef maxNameWidth) {
        // scores are placed after the widest name, so undo the widening a screen capped column has no room for
        int overflow = (showHead ? PolyPlusBadge.TAB_HEAD_ADVANCE : 0) + maxNameWidth.get() + scoreWidth + 13 - columnWidth;
        if (overflow > 0) maxNameWidth.set(Math.max(polyplus$vanillaNameWidth, maxNameWidth.get() - overflow));
        // the column is vanilla's width here, so the badge may not fit
        polyplus$nameColumn = showHead && polyplus$serverLayout ? columnWidth - scoreWidth - PolyPlusBadge.TAB_HEAD_ADVANCE - 13 : Integer.MAX_VALUE;
        return columnWidth;
    }

    @WrapOperation(
        method = "render",
        at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;drawWithShadow(Ljava/lang/String;FFI)I", ordinal = 1),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;drawWithShadow(Ljava/lang/String;FFI)I", ordinal = 2)
        }
    )
    private int polyplus$tabBadge(Font font, String text, float x, float y, int color, Operation<Integer> original, @Local PlayerInfo info) {
        int offset = 0;
        if (polyplus$badged(info)) {
            if (font.width(text) + PolyPlusBadge.BADGE_ADVANCE <= polyplus$nameColumn) {
                polyplus$queueBadge((int) x, (int) y, 0);
                offset = PolyPlusBadge.BADGE_ADVANCE;
            } else polyplus$queueBadge((int) x - PolyPlusBadge.TAB_HEAD_ADVANCE, (int) y, 1);
        }
        return original.call(font, text, x + offset, y, color);
    }

    // argentum batches the backgrounds until render returns, so draw badges after its wrapper
    @WrapMethod(method = "render", order = 2000)
    private void polyplus$drawBadges(int width, Scoreboard scoreboard, Objective objective, Operation<Void> original) {
        polyplus$badgeCount = 0;
        try {
            original.call(width, scoreboard, objective);
        } finally {
            for (int i = 0; i < polyplus$badgeCount; i++) {
                int x = polyplus$badges[i * 3];
                int y = polyplus$badges[i * 3 + 1];
                if (polyplus$badges[i * 3 + 2] != 0) PolyPlusBadge.blitTabHead(x, y);
                else PolyPlusBadge.blitTab(x, y);
            }
            polyplus$badgeCount = 0;
        }
    }

    @Unique
    private int[] polyplus$badges = new int[48];

    @Unique
    private int polyplus$badgeCount;

    @Unique
    private void polyplus$queueBadge(int x, int y, int onHead) {
        int index = polyplus$badgeCount++ * 3;
        if (index + 2 >= polyplus$badges.length) polyplus$badges = Arrays.copyOf(polyplus$badges, polyplus$badges.length * 2);
        polyplus$badges[index] = x;
        polyplus$badges[index + 1] = y;
        polyplus$badges[index + 2] = onHead;
    }

    @Unique
    private boolean polyplus$foundGlyphs;

    @Unique
    private boolean polyplus$serverLayout;

    @Unique
    private int polyplus$measuredRows;

    @Unique
    private int polyplus$vanillaNameWidth;

    @Unique
    private int polyplus$badgedNameWidth;

    @Unique
    private int polyplus$nameColumn;

    @Unique
    private static boolean polyplus$badged(PlayerInfo info) {
        return info != null && PolyPlusBadge.shouldBadgeTab(info);
    }
}
*///?}
