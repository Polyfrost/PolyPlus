package org.polyfrost.polyplus.mixin.compat.argentum;

//? if = 1.8.9 {
/*import org.embeddedt.embeddium.impl.render.shader.ShaderLoader;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.client.lobby.LobbySodiumWave;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "org.embeddedt.embeddium.impl.render.shader.ShaderLoader", remap = false)
public class MixinCeleritasShaderLoaderLobby {
    @Unique
    private static final String POLYPLUS_LOBBY_PREFIX = "sodium:polyplus_lobby/";

    @WrapMethod(method = "getShaderSource(Ljava/lang/String;)Ljava/lang/String;", remap = false, require = 0, expect = 0)
    private static String polyplus$lobbySource(String name, Operation<String> original) {
        if (!name.startsWith(POLYPLUS_LOBBY_PREFIX)) return original.call(name);
        String source = ShaderLoader.getShaderSource("sodium:" + name.substring(POLYPLUS_LOBBY_PREFIX.length()));
        String patched = name.endsWith(".vsh")
                ? LobbySodiumWave.patchVertex(source, LobbySodiumWave.Flavour.CELERITAS)
                : LobbySodiumWave.patchFragment(source, LobbySodiumWave.Flavour.CELERITAS);
        return patched != null ? patched : source;
    }
}
*///?}
