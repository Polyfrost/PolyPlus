package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import net.minecraft.client.resource.pack.ResourcePacks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.spongepowered.asm.mixin.Final;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.File;
import java.nio.file.Path;

@Mixin(ResourcePacks.UnopenedPack.class)
public abstract class PackUnopenedPackMixin {
    @Shadow @Final private File file;
    @Shadow @Final ResourcePacks loader;

    @WrapMethod(method = "getName")
    private String polyplus$nestedName(Operation<String> original) {
        String nested = polyplus$nestedPath();
        if (nested != null) return nested;
        return original.call();
    }

    @WrapMethod(method = "toString")
    private String polyplus$nestedKey(Operation<String> original) {
        String nested = polyplus$nestedPath();
        if (nested != null) {
            return String.format("%s:%s:%d", nested, this.file.isDirectory() ? "folder" : "zip", this.file.lastModified());
        }
        return original.call();
    }

    @Unique
    private @Nullable String polyplus$nestedPath() {
        File root = this.loader.getDirectory();
        if (root == null || this.file == null) return null;
        Path base = root.toPath().toAbsolutePath().normalize();
        Path path = this.file.toPath().toAbsolutePath().normalize();
        Path parent = path.getParent();
        if (parent == null || parent.equals(base) || !path.startsWith(base)) return null;
        return base.relativize(path).toString().replace('\\', '/');
    }
}
*///?}
