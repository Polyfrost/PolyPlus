package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.polyfrost.polyplus.client.emoji.EmojiRegistry;
import org.polyfrost.polyplus.client.utils.ServerUtils;
import org.polyfrost.polyplus.compat.E4mcCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if < 1.21.11 {
/*import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.injection.ModifyArg;
*///?}

@Mixin(ChatComponent.class)
public class MixinChatComponent {
    //? if < 1.21.11 {
    /*// emoji are applied to the display lines only, so the stored message stays comparable for chat compacting mods
    @ModifyArg(
        method = "addMessageToDisplayQueue",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/client/gui/Font;)Ljava/util/List;"),
        index = 0
    )
    private FormattedText polyplus$emojiLines(FormattedText text) {
        return EmojiRegistry.transformForViewer(text);
    }
    *///?}

    @WrapMethod(
            //? if >= 26.1 {
            method = "addClientSystemMessage"
            //?} else {
            /*method = "addMessage(Lnet/minecraft/network/chat/Component;)V"
            *///?}
    )
    private void polyplus$hideBobbyUpgradeMessage(Component message, Operation<Void> original) {
        if (polyplus$isBobbyUpgradeMessage(message) && ServerUtils.isOnHypixel()) {
            return;
        }
        original.call(message);
    }

    @Inject(
            //? if >= 26.1 {
            method = "addClientSystemMessage",
            //?} else {
            /*method = "addMessage(Lnet/minecraft/network/chat/Component;)V",
            *///?}
            at = @At("HEAD")
    )
    private void polyplus$observeE4mcLink(Component message, CallbackInfo ci) {
        E4mcCompat.observe(message);
    }

    @Unique
    private static boolean polyplus$isBobbyUpgradeMessage(Component message) {
        if (!(message.getContents() instanceof TranslatableContents contents)) {
            return false;
        }
        String key = contents.getKey();
        return "bobby.upgrade.required".equals(key) || "bobby.upgrade.fallback_world".equals(key);
    }
}
//?} else {
/*import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.polyfrost.polyplus.client.emoji.EmojiRegistry;
import org.polyfrost.polyplus.compat.E4mcCompat;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public class MixinChatComponent {
    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"))
    private void polyplus$observeE4mcLink(Component message, CallbackInfo ci) {
        E4mcCompat.observe(message);
    }

    // emoji are applied to the display lines only, so the stored message stays comparable for chat compacting mods
    @ModifyArg(
        method = "addMessage(Lnet/minecraft/network/chat/Component;IIZ)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapText(Lnet/minecraft/network/chat/Component;ILnet/minecraft/client/gui/Font;ZZ)Ljava/util/List;"),
        index = 0
    )
    private @Nullable Component polyplus$emojiLines(@Nullable Component text) {
        return EmojiRegistry.transformLegacy(text);
    }
}
*///?}
