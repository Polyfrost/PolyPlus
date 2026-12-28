package org.polyfrost.polyplus.mixin.client;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.resource.pack.ResourcePacks;
import org.polyfrost.polyplus.client.gui.screens.packs.PackFolders;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.io.File;
import java.io.FileFilter;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Mixin(ResourcePacks.class)
public abstract class PackResourcePacksMixin {
    @Shadow @Final private static FileFilter FILE_FILTER;
    @Shadow @Final private File directory;

    @ModifyReturnValue(method = "discoverAvailablePacks", at = @At("RETURN"))
    private List<File> polyplus$discoverNestedPacks(List<File> original) {
        if (!this.directory.isDirectory()) return original;
        List<File> found = new ArrayList<>(original);
        polyplus$walk(this.directory, 0, found, new HashSet<>());
        return found;
    }

    @Unique
    private static void polyplus$walk(File dir, int depth, List<File> found, Set<Path> ancestors) {
        if (depth >= PackFolders.MAX_DEPTH) return;
        Path real;
        try {
            real = dir.toPath().toRealPath();
        } catch (IOException e) {
            return;
        }
        if (!ancestors.add(real)) return;
        File[] children = dir.listFiles();
        if (children == null) {
            ancestors.remove(real);
            return;
        }
        Arrays.sort(children);
        for (File child : children) {
            if (!child.isDirectory() || child.getName().startsWith(".")) continue;
            if (new File(child, "pack.mcmeta").isFile()) continue;
            try {
                if (ancestors.contains(child.toPath().toRealPath())) continue;
            } catch (IOException e) {
                continue;
            }
            File[] packs = child.listFiles(FILE_FILTER);
            if (packs != null) {
                Arrays.sort(packs);
                found.addAll(Arrays.asList(packs));
            }
            polyplus$walk(child, depth + 1, found, ancestors);
        }
        ancestors.remove(real);
    }
}
*///?}
