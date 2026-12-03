package org.polyfrost.polyplus.mixin.compat.packedpacks;

import com.google.gson.Gson;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.nio.file.Path;
import java.util.function.Supplier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "io.github.fishstiz.packed_packs.config.JsonLoader", remap = false)
public class MixinJsonLoader {
    @Unique
    private static final Logger polyplus$LOGGER = LogManager.getLogger("PolyPlus/Compat");

    @WrapOperation(
            method = {
                    "loadOrCreate",
                    "loadOrCreateJson",
                    "loadJsonOrDefault",
                    "loadOrDefault(Ljava/nio/file/Path;Ljava/lang/Class;Ljava/util/function/Supplier;)Ljava/lang/Object;"
            },
            at = @At(value = "INVOKE", target = "Lcom/google/gson/Gson;fromJson(Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Object;"),
            remap = false,
            require = 0,
            expect = 0
    )
    private static Object polyplus$defaultsForEmptyFile(Gson gson, String json, Class<?> type, Operation<Object> original, @Local(argsOnly = true) Path path, @Local(argsOnly = true) Supplier<?> defaultFactory) {
        Object loaded = original.call(gson, json, type);
        if (loaded != null) return loaded;
        polyplus$LOGGER.warn("Packed Packs file {} is empty, loading its defaults", path);
        return defaultFactory.get();
    }
}
