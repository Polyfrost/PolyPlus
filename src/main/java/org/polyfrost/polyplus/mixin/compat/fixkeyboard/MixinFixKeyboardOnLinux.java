package org.polyfrost.polyplus.mixin.compat.fixkeyboard;

//? if > 1.8.9 && < 26.1 {
/*import com.bawnorton.mixinsquared.TargetHandler;
import net.minecraft.client.KeyboardHandler;
import org.lwjgl.glfw.GLFW;
import org.polyfrost.compose.minecraft.platform.McWindow;
import org.polyfrost.polyplus.client.utils.ClientPlatform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KeyboardHandler.class, priority = 1500)
public class MixinFixKeyboardOnLinux {
    @TargetHandler(mixin = "com.ishland.fixkeyboardonlinux.mixin.MixinKeyboard", name = "beforeOnChar")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$keepComposedChars(CallbackInfo original, CallbackInfo ci) {
        if (polyplus$composesChars()) ci.cancel();
    }

    @Unique
    private static boolean polyplus$composesChars() {
        if (ClientPlatform.INSTANCE.isMac()) return !polyplus$isDown(GLFW.GLFW_KEY_LEFT_SUPER, GLFW.GLFW_KEY_RIGHT_SUPER);
        return ClientPlatform.INSTANCE.isWindows()
                && polyplus$isDown(GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL)
                && polyplus$isDown(GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT);
    }

    @Unique
    private static boolean polyplus$isDown(int left, int right) {
        long window = McWindow.handle();
        return GLFW.glfwGetKey(window, left) == GLFW.GLFW_PRESS || GLFW.glfwGetKey(window, right) == GLFW.GLFW_PRESS;
    }
}
*///?}
