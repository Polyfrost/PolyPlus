package org.polyfrost.polyplus.mixin;

import com.moulberry.mixinconstraints.ConstraintsMixinPlugin;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.transformer.ClassInfo;

public class PolyPlusMixinPlugin extends ConstraintsMixinPlugin {
    private static final Logger LOGGER = LogManager.getLogger("PolyPlus/Compat");
    private static final String COMPAT = "org.polyfrost.polyplus.mixin.compat.";
    private static final String SODIUM = "sodium";
    private static final String IRIS = "iris";
    private static final String VOXY = "voxy";
    private static final String ARGENTUM = "argentum";
    private static final String CELERITAS = "org_embeddedt_celeritas_celeritas-common";

    private static final Map<String, String[]> TESTED = new HashMap<>();
    private static final Map<String, String[]> GATED = new HashMap<>();
    private static final Map<String, Boolean> CHECKED = new ConcurrentHashMap<>();
    private static final Map<String, String[]> TARGETS = new HashMap<>();

    static {
        tested(VOXY, "0.2");
        //? if >= 26.1 {
        tested(SODIUM, "0.9");
        tested(IRIS, "1.11");
        //?} else if >= 1.21.11 {
        /*tested(SODIUM, "0.8");
        tested(IRIS, "1.10");
        *///?} else if > 1.8.9 {
        /*tested(SODIUM, "0.8");
        tested(IRIS, "1.8");
        *///?} else {
        /*tested(ARGENTUM, "1.0", "1.1", "1.2", "1.3");
        tested(CELERITAS, "2.5", "2.6");
        *///?}

        gate("sodium.MixinDefaultChunkRendererLobby", SODIUM);
        gate("sodium.MixinShaderChunkRendererLobby", SODIUM);
        gate("sodium.MixinShaderChunkRendererPipelineLobby", SODIUM);
        gate("sodium.MixinShaderLoaderLobby", SODIUM);
        gate("sodium.MixinSodiumTerrainPipelinesLobby", SODIUM);
        gate("sodium.MixinSodiumWorldRendererLobby", SODIUM);
        gate("iris.MixinIrisDHCompat", IRIS);
        gate("iris.MixinIrisPipelineManager", IRIS);
        gate("iris.MixinIrisTransformPatcher", IRIS);
        gate("iris.MixinVoxySamplers", IRIS, VOXY);
        gate("iris.MixinVoxyUniforms", IRIS, VOXY);
        targets("iris.MixinVoxySamplers", "addSamplers", "(Lnet/irisshaders/iris/pipeline/IrisRenderingPipeline;Lnet/irisshaders/iris/gl/sampler/SamplerHolder;)V");
        targets("iris.MixinVoxyUniforms", "getProjection", "()Lorg/joml/Matrix4f;", "getModelView", "()Lorg/joml/Matrix4f;", "getViewProjection", "()Lorg/joml/Matrix4f;");
        gate("argentum.MixinCeleritasBlockEntityLobby", ARGENTUM, CELERITAS);
        gate("argentum.MixinCeleritasShaderChunkRendererLobby", ARGENTUM, CELERITAS);
        gate("argentum.MixinCeleritasShaderLoaderLobby", ARGENTUM, CELERITAS);
    }

    private static void tested(String mod, String... versions) {
        TESTED.put(mod, versions);
    }

    private static void gate(String mixin, String... mods) {
        GATED.put(COMPAT + mixin, mods);
    }

    // Name/descriptor pairs a @Pseudo mixin needs on its target. Its injectors stay require = 0 so a
    // renamed method in a third-party mod can't crash the game; this check makes that case log instead.
    private static void targets(String mixin, String... methods) {
        TARGETS.put(COMPAT + mixin, methods);
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String[] mods = GATED.get(mixinClassName);
        if (mods != null) {
            for (String mod : mods) {
                if (!compatEnabled(mod)) return false;
            }
        }
        if (!targetsPresent(targetClassName, mixinClassName)) return false;
        return super.shouldApplyMixin(targetClassName, mixinClassName);
    }

    private static boolean targetsPresent(String targetClassName, String mixinClassName) {
        String[] methods = TARGETS.get(mixinClassName);
        if (methods == null) return true;
        ClassInfo target = ClassInfo.forName(targetClassName);
        if (target == null) return false;
        for (int i = 0; i < methods.length; i += 2) {
            if (target.findMethod(methods[i], methods[i + 1], ClassInfo.INCLUDE_ALL) == null) {
                LOGGER.warn("Skipping {}: {}.{}{} not found", mixinClassName, targetClassName, methods[i], methods[i + 1]);
                return false;
            }
        }
        return true;
    }

    public static boolean compatEnabled(String modId) {
        return CHECKED.computeIfAbsent(modId, PolyPlusMixinPlugin::check);
    }

    private static boolean check(String modId) {
        String[] tested = TESTED.get(modId);
        if (tested == null) return true;
        Optional<ModContainer> mod = FabricLoader.getInstance().getModContainer(modId);
        if (!mod.isPresent()) return true;
        String version = mod.get().getMetadata().getVersion().getFriendlyString();
        for (String prefix : tested) {
            if (version.startsWith(prefix + ".")) return true;
        }
        LOGGER.warn("Lobby enhancements for {} are disabled: version {} is outside the tested {}.x range", modId, version, String.join(".x/", tested));
        return false;
    }
}
