package org.polyfrost.polyplus.mixin.compat.sodium;

//? if > 1.8.9 {
import java.util.Iterator;
import java.util.concurrent.ConcurrentLinkedDeque;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.BuilderTaskOutput;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.executor.ChunkJobResult;
import net.minecraft.client.multiplayer.ClientLevel;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager", remap = false)
public class MixinRenderSectionManagerTeardown {
    @Unique
    private static final Logger polyplus$LOGGER = LogManager.getLogger("PolyPlus/SodiumTeardown");

    @Shadow(remap = false)
    @Final
    private ConcurrentLinkedDeque<ChunkJobResult<? extends BuilderTaskOutput>> buildResults;

    @Shadow(remap = false)
    @Final
    private ClientLevel level;

    @Inject(
            method = "destroy",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/executor/ChunkBuilder;shutdown()V",
                    shift = At.Shift.AFTER
            ),
            remap = false,
            require = 0
    )
    private void polyplus$dropFailedLobbyBuilds(CallbackInfo ci) {
        if (!LobbyScene.INSTANCE.isSceneLevel(level)) return;
        int dropped = 0;
        RuntimeException first = null;
        Iterator<ChunkJobResult<? extends BuilderTaskOutput>> results = buildResults.iterator();
        while (results.hasNext()) {
            ChunkJobResult<? extends BuilderTaskOutput> result = results.next();
            try {
                result.unwrap();
            } catch (RuntimeException error) {
                if (first == null) first = error;
                dropped++;
                //? if >= 26.1 {
                result.clearJobFromSection();
                //?}
                results.remove();
            }
        }
        if (first != null) polyplus$LOGGER.warn("Dropped {} failed lobby chunk builds while unloading the Sodium renderer", dropped, first);
    }
}
//?}
