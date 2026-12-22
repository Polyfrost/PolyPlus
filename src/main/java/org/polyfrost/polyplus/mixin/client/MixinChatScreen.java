package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.polyfrost.polyplus.client.emoji.EmojiChatPicker;
import org.polyfrost.polyplus.client.emoji.EmojiRegistry;
import org.polyfrost.polyplus.client.emoji.EmojiOverlayAccess;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?}

//? if >= 1.21.10 {
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//?}

//? if < 26.1 {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}

@Mixin(ChatScreen.class)
public abstract class MixinChatScreen extends Screen implements EmojiOverlayAccess {
    @Shadow
    protected EditBox input;
    @Shadow
    private CommandSuggestions commandSuggestions;

    protected MixinChatScreen(Component title) {
        super(title);
    }

    @Unique
    private static final Pattern POLYPLUS$TOKEN = Pattern.compile("(?<![A-Za-z0-9_:/.+\\-]):([a-z0-9_+\\-]{2,})$");
    @Unique
    private static final int POLYPLUS$MAX = 10;
    @Unique
    private static final int POLYPLUS_LINE_H = 12;
    @Unique
    private static final int POLYPLUS_CHAT_BACKGROUND = 0x80000000;

    @Unique
    private final EmojiChatPicker polyplus$picker = new EmojiChatPicker();

    @Unique
    private List<String> polyplus$suggestions = Collections.emptyList();
    @Unique
    private int polyplus$selected = 0;
    @Unique
    private int polyplus$tokenStart = -1;
    @Unique
    private @Nullable String polyplus$token;
    @Unique
    private int polyplus$dismissedStart = -1;

    @Override
    public boolean polyplus$emojiOverlayOpen() {
        return polyplus$picker.isOpen() || !polyplus$suggestions.isEmpty();
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void polyplus$installEmojiFormatter(CallbackInfo ci) {
        if (input == null) return;
        //? if >= 1.21.10 {
        input.addFormatter((str, offset) -> polyplus$formatInput(str));
        //?} else {
        /*input.setFormatter((str, offset) -> polyplus$formatInput(str));
        *///?}
    }

    @Unique
    private FormattedCharSequence polyplus$formatInput(String str) {
        if (EmojiRegistry.enabled()) {
            FormattedCharSequence styled = EmojiRegistry.styleInput(str, Style.EMPTY);
            if (styled != null) return styled;
        }
        return FormattedCharSequence.forward(str, Style.EMPTY);
    }

    @Unique
    private void polyplus$refresh() {
        polyplus$suggestions = Collections.emptyList();
        polyplus$tokenStart = -1;
        if (input == null || !EmojiRegistry.enabled()) {
            polyplus$token = null;
            return;
        }
        if (commandSuggestions != null && commandSuggestions.isVisible()) {
            polyplus$token = null;
            return;
        }
        String value = input.getValue();
        int cursor = Math.min(input.getCursorPosition(), value.length());
        Matcher m = POLYPLUS$TOKEN.matcher(value.substring(0, cursor));
        if (!m.find()) {
            polyplus$dismissedStart = -1;
            polyplus$token = null;
            return;
        }
        if (m.start() == polyplus$dismissedStart) {
            polyplus$token = null;
            return;
        }
        polyplus$dismissedStart = -1;
        String prefix = m.group(1);
        List<String> found = EmojiRegistry.completions(prefix, POLYPLUS$MAX);
        if (found.isEmpty()) {
            polyplus$token = null;
            return;
        }
        if (!prefix.equals(polyplus$token)) {
            polyplus$selected = 0;
            polyplus$token = prefix;
        }
        polyplus$suggestions = found;
        polyplus$tokenStart = m.start();
        if (polyplus$selected >= found.size()) polyplus$selected = 0;
    }

    @Unique
    private boolean polyplus$accept() {
        if (polyplus$suggestions.isEmpty() || polyplus$tokenStart < 0) return false;
        String alias = polyplus$suggestions.get(polyplus$selected);
        String value = input.getValue();
        int cursor = Math.min(input.getCursorPosition(), value.length());
        String before = value.substring(0, polyplus$tokenStart);
        String after = value.substring(cursor);
        String insert = ":" + alias + ":";
        input.setValue(before + insert + after);
        input.setCursorPosition((before + insert).length());
        polyplus$suggestions = Collections.emptyList();
        polyplus$tokenStart = -1;
        polyplus$token = null;
        return true;
    }

    @Unique
    private boolean polyplus$handleKey(int key, boolean shiftDown) {
        if (polyplus$picker.handleKey(key, shiftDown, this::polyplus$insertEmoji)) return true;
        if (polyplus$suggestions.isEmpty()) return false;
        int n = polyplus$suggestions.size();
        return switch (key) {
            case InputConstants.KEY_UP -> {
                polyplus$selected = (polyplus$selected - 1 + n) % n;
                yield true;
            }
            case InputConstants.KEY_DOWN -> {
                polyplus$selected = (polyplus$selected + 1) % n;
                yield true;
            }
            case InputConstants.KEY_TAB, InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> polyplus$accept();
            case InputConstants.KEY_ESCAPE -> {
                polyplus$dismissedStart = polyplus$tokenStart;
                polyplus$suggestions = Collections.emptyList();
                polyplus$tokenStart = -1;
                polyplus$token = null;
                yield true;
            }
            default -> false;
        };
    }

    @Inject(
            //? if >= 26.4 {
            method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
            //?} elif >= 26.1 {
            /*method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
            *///?} else {
            /*method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
            *///?}
            at = @At("TAIL")
    )
    private void polyplus$renderEmoji(
            //? if >= 26.1 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphics graphics,
            *///?}
        //? if < 26.4
        //int mouseX, int mouseY, float delta,
            CallbackInfo ci
    ) {
        // Vanilla draws chat lines in this same stratum, and text renders after all fills in a stratum,
        // so without this the chat text shows on top of the picker panel and suggestion list.
        //? if >= 1.21.6
        graphics.nextStratum();
        Font font = Minecraft.getInstance().font;
        if (input != null && EmojiRegistry.enabled()) {
            polyplus$picker.layout(input.getX(), input.getY(), input.getWidth());
            //? if >= 26.4 {
            polyplus$picker.render(graphics, font, graphics.mouseX(), graphics.mouseY());
            //?} else
            //polyplus$picker.render(graphics, font, mouseX, mouseY);
        }
        polyplus$refresh();
        if (polyplus$suggestions.isEmpty() || polyplus$picker.isOpen()) return;
        int x = input.getX();
        int bottom = input.getY() - 2;
        int top = bottom - polyplus$suggestions.size() * POLYPLUS_LINE_H;
        int width = 0;
        for (String a : polyplus$suggestions) width = Math.max(width, font.width(EmojiRegistry.suggestionRow(a)));
        width += 6;
        graphics.fill(x, top, x + width, bottom, Minecraft.getInstance().options.getBackgroundColor(POLYPLUS_CHAT_BACKGROUND));
        for (int i = 0; i < polyplus$suggestions.size(); i++) {
            int rowY = top + i * POLYPLUS_LINE_H;
            if (i == polyplus$selected) graphics.fill(x, rowY, x + width, rowY + POLYPLUS_LINE_H, 0x40FFFFFF);
            int color = i == polyplus$selected ? 0xFFFFFF00 : 0xFFAAAAAA;
            //? if >= 26.1 {
            graphics.text(font, EmojiRegistry.suggestionRow(polyplus$suggestions.get(i)), x + 3, rowY + 2, color);
            //?} else {
            /*graphics.drawString(font, EmojiRegistry.suggestionRow(polyplus$suggestions.get(i)), x + 3, rowY + 2, color);
            *///?}
        }
    }

    //? if >= 1.21.10 {
    @Override
    public boolean charTyped(CharacterEvent event) {
        return polyplus$picker.charTyped(event.codepoint()) || super.charTyped(event);
    }
    //?} else {
    /*@Override
    public boolean charTyped(char codepoint, int modifiers) {
        return polyplus$picker.charTyped(codepoint) || super.charTyped(codepoint, modifiers);
    }
    *///?}

    @WrapMethod(
            //? if >= 1.21.10 {
            method = "keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z"
            //?} else {
            /*method = "keyPressed(III)Z"
            *///?}
    )
    //? if >= 1.21.10 {
    private boolean polyplus$keyPressed(KeyEvent event, Operation<Boolean> original) {
        return polyplus$handleKey(event.key(), event.hasShiftDown()) || original.call(event);
    }
    //?} else {
    /*private boolean polyplus$keyPressed(int key, int scan, int mods, Operation<Boolean> original) {
        return polyplus$handleKey(key, Screen.hasShiftDown()) || original.call(key, scan, mods);
    }
    *///?}

    @Unique
    private boolean polyplus$emojiClicked(double mouseX, double mouseY, int button, boolean shiftDown) {
        if (input == null || !EmojiRegistry.enabled()) return false;
        polyplus$picker.layout(input.getX(), input.getY(), input.getWidth());
        return polyplus$picker.mouseClicked(mouseX, mouseY, button, shiftDown, this::polyplus$insertEmoji);
    }

    @Unique
    private boolean polyplus$emojiScrolled(double mouseX, double mouseY, double deltaY) {
        if (input == null || !EmojiRegistry.enabled()) return false;
        polyplus$picker.layout(input.getX(), input.getY(), input.getWidth());
        return polyplus$picker.mouseScrolled(mouseX, mouseY, deltaY);
    }

    @Unique
    private void polyplus$insertEmoji(String alias) {
        String value = input.getValue();
        int cursor = Math.min(input.getCursorPosition(), value.length());
        String insert = ":" + alias + ":";
        input.setValue(value.substring(0, cursor) + insert + value.substring(cursor));
        input.setCursorPosition(cursor + insert.length());
    }

    @WrapMethod(
            //? if >= 1.21.10 {
            method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"
            //?} else {
            /*method = "mouseClicked(DDI)Z"
            *///?}
    )
    //? if >= 1.21.10 {
    private boolean polyplus$mouseClicked(MouseButtonEvent event, boolean doubleClick, Operation<Boolean> original) {
        if (polyplus$emojiClicked(event.x(), event.y(), event.button(), event.hasShiftDown())) return true;
        return original.call(event, doubleClick);
    }
    //?} else {
    /*private boolean polyplus$mouseClicked(double mouseX, double mouseY, int button, Operation<Boolean> original) {
        if (polyplus$emojiClicked(mouseX, mouseY, button, Screen.hasShiftDown())) return true;
        return original.call(mouseX, mouseY, button);
    }
    *///?}

    @WrapMethod(method = "mouseScrolled(DDDD)Z")
    private boolean polyplus$mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY, Operation<Boolean> original) {
        if (polyplus$emojiScrolled(mouseX, mouseY, deltaY)) return true;
        return original.call(mouseX, mouseY, deltaX, deltaY);
    }
}
//?} else {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiElement;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.Font;
import org.lwjgl.input.Mouse;
import com.mojang.blaze3d.platform.InputConstants;
import org.polyfrost.oneconfig.internal.legacy.KeyCodes;
import org.polyfrost.polyplus.client.emoji.EmojiChatPicker;
import org.polyfrost.polyplus.client.emoji.EmojiRegistry;
import org.polyfrost.polyplus.client.emoji.EmojiOverlayAccess;
import org.polyfrost.polyplus.client.emoji.PickerGraphics;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(ChatScreen.class)
public abstract class MixinChatScreen extends Screen implements EmojiOverlayAccess {
    @Shadow protected EditBox input;

    @Unique private static final Pattern POLYPLUS$TOKEN = Pattern.compile("(?<![A-Za-z0-9_:/.+\\-]):([a-z0-9_+\\-]{2,})$");
    @Unique private static final int POLYPLUS$MAX = 10;
    @Unique private static final int POLYPLUS_LINE_H = 12;
    @Unique private static final int POLYPLUS_CHAT_BACKGROUND = 0x80000000;

    @Unique private final EmojiChatPicker polyplus$picker = new EmojiChatPicker();

    @Unique private List<String> polyplus$suggestions = Collections.emptyList();
    @Unique private int polyplus$selected = 0;
    @Unique private int polyplus$tokenStart = -1;
    @Unique private @Nullable String polyplus$token;
    @Unique private int polyplus$dismissedStart = -1;

    @Override
    public boolean polyplus$emojiOverlayOpen() {
        return polyplus$picker.isOpen() || !polyplus$suggestions.isEmpty();
    }

    @Unique
    private void polyplus$layout() {
        polyplus$picker.layout(input.x, input.y, input.getInnerWidth());
    }

    @Unique
    private void polyplus$refresh() {
        polyplus$suggestions = Collections.emptyList();
        polyplus$tokenStart = -1;
        if (input == null || !EmojiRegistry.enabled()) {
            polyplus$token = null;
            return;
        }
        String value = input.getValue();
        int cursor = Math.min(input.getCursor(), value.length());
        Matcher m = POLYPLUS$TOKEN.matcher(value.substring(0, cursor));
        if (!m.find()) {
            polyplus$dismissedStart = -1;
            polyplus$token = null;
            return;
        }
        if (m.start() == polyplus$dismissedStart) {
            polyplus$token = null;
            return;
        }
        polyplus$dismissedStart = -1;
        String prefix = m.group(1);
        List<String> found = EmojiRegistry.completions(prefix, POLYPLUS$MAX);
        if (found.isEmpty()) {
            polyplus$token = null;
            return;
        }
        if (!prefix.equals(polyplus$token)) {
            polyplus$selected = 0;
            polyplus$token = prefix;
        }
        polyplus$suggestions = found;
        polyplus$tokenStart = m.start();
        if (polyplus$selected >= found.size()) polyplus$selected = 0;
    }

    @Unique
    private boolean polyplus$accept() {
        if (polyplus$suggestions.isEmpty() || polyplus$tokenStart < 0) return false;
        String alias = polyplus$suggestions.get(polyplus$selected);
        String value = input.getValue();
        int cursor = Math.min(input.getCursor(), value.length());
        String before = value.substring(0, polyplus$tokenStart);
        String after = value.substring(cursor);
        String insert = ":" + alias + ":";
        input.setValue(before + insert + after);
        input.setCursor((before + insert).length());
        polyplus$suggestions = Collections.emptyList();
        polyplus$tokenStart = -1;
        polyplus$token = null;
        return true;
    }

    @Unique
    private boolean polyplus$handleKey(int key, boolean shiftDown) {
        if (polyplus$picker.handleKey(key, shiftDown, this::polyplus$insertEmoji)) return true;
        if (polyplus$suggestions.isEmpty()) return false;
        int n = polyplus$suggestions.size();
        return switch (key) {
            case InputConstants.KEY_UP -> {
                polyplus$selected = (polyplus$selected - 1 + n) % n;
                yield true;
            }
            case InputConstants.KEY_DOWN -> {
                polyplus$selected = (polyplus$selected + 1) % n;
                yield true;
            }
            case InputConstants.KEY_TAB, InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> polyplus$accept();
            case InputConstants.KEY_ESCAPE -> {
                polyplus$dismissedStart = polyplus$tokenStart;
                polyplus$suggestions = Collections.emptyList();
                polyplus$tokenStart = -1;
                polyplus$token = null;
                yield true;
            }
            default -> false;
        };
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void polyplus$renderEmoji(int mouseX, int mouseY, float delta, CallbackInfo ci) {
        Font font = Minecraft.getInstance().font;
        if (input != null && EmojiRegistry.enabled()) {
            polyplus$layout();
            polyplus$picker.render(PickerGraphics.INSTANCE, font, mouseX, mouseY);
        }
        polyplus$refresh();
        if (polyplus$suggestions.isEmpty() || polyplus$picker.isOpen()) return;
        int x = input.x;
        int bottom = input.y - 2;
        int top = bottom - polyplus$suggestions.size() * POLYPLUS_LINE_H;
        int width = 0;
        for (String a : polyplus$suggestions) width = Math.max(width, font.width(EmojiRegistry.suggestionText(a)));
        width += 6;
        GuiElement.fill(x, top, x + width, bottom, POLYPLUS_CHAT_BACKGROUND);
        for (int i = 0; i < polyplus$suggestions.size(); i++) {
            int rowY = top + i * POLYPLUS_LINE_H;
            if (i == polyplus$selected) GuiElement.fill(x, rowY, x + width, rowY + POLYPLUS_LINE_H, 0x40FFFFFF);
            int color = i == polyplus$selected ? 0xFFFFFF00 : 0xFFAAAAAA;
            font.drawWithShadow(EmojiRegistry.suggestionText(polyplus$suggestions.get(i)), x + 3, rowY + 2, color);
        }
    }

    @WrapMethod(method = "keyPressed")
    private void polyplus$keyPressed(char chr, int key, Operation<Void> original) {
        if (polyplus$handleKey(KeyCodes.fromLegacy(key).getValue(), Screen.hasShiftDown())
                || (chr >= ' ' && polyplus$picker.charTyped(chr))) {
            return;
        }
        original.call(chr, key);
    }

    @WrapMethod(method = "mouseClicked")
    private void polyplus$mouseClicked(int mouseX, int mouseY, int button, Operation<Void> original) {
        if (input == null || !EmojiRegistry.enabled()) { original.call(mouseX, mouseY, button); return; }
        polyplus$layout();
        if (polyplus$picker.mouseClicked(mouseX, mouseY, KeyCodes.mouseFromLegacy(button), Screen.hasShiftDown(), this::polyplus$insertEmoji)) return;
        original.call(mouseX, mouseY, button);
    }

    @WrapMethod(method = "handleMouse")
    private void polyplus$mouseScrolled(Operation<Void> original) {
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || input == null || !EmojiRegistry.enabled()) { original.call(); return; }
        int mouseX = Mouse.getEventX() * this.width / this.minecraft.width;
        int mouseY = this.height - Mouse.getEventY() * this.height / this.minecraft.height - 1;
        polyplus$layout();
        if (polyplus$picker.mouseScrolled(mouseX, mouseY, wheel)) return;
        original.call();
    }

    @Unique
    private void polyplus$insertEmoji(String alias) {
        String value = input.getValue();
        int cursor = Math.min(input.getCursor(), value.length());
        String insert = ":" + alias + ":";
        input.setValue(value.substring(0, cursor) + insert + value.substring(cursor));
        input.setCursor(cursor + insert.length());
    }
}
*///?}
