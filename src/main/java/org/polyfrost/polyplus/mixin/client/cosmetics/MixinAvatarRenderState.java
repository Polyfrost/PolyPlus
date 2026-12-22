package org.polyfrost.polyplus.mixin.client.cosmetics;

//? if >= 1.21.10 {
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.polyfrost.polyplus.client.cosmetics.access.AvatarEmoteRenderAccess;
import org.polyfrost.polyplus.client.cosmetics.signals.PlayerSignalRecord;
import org.polyfrost.polyplus.client.cosmetics.signals.PlayerSignalsRenderAccess;
import org.polyfrost.polyplus.client.emotes.playback.EmoteController;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
public class MixinAvatarRenderState implements AvatarEmoteRenderAccess, PlayerSignalsRenderAccess {
    @Unique
    private @Nullable EmoteController polyplus$boundEmoteController;

    @Override
    public EmoteController polyplus$boundEmoteController() {
        EmoteController controller = polyplus$boundEmoteController;
        if (controller == null) {
            controller = new EmoteController();
            polyplus$boundEmoteController = controller;
        }
        return controller;
    }

    @Override
    public void polyplus$bindEmoteController(EmoteController controller) {
        polyplus$boundEmoteController = controller;
    }

    @Unique
    private @Nullable PlayerSignalRecord polyplus$signals;

    @Override
    public @Nullable PlayerSignalRecord polyplus$signals() {
        return polyplus$signals;
    }

    @Override
    public void polyplus$setSignals(@Nullable PlayerSignalRecord record) {
        polyplus$signals = record;
    }
}
//?}
