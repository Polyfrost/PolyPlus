package org.polyfrost.polyplus.mixin.client.cosmetics;

//? if = 1.8.9 {
/*import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.8.9's AbstractClientPlayer doesn't override tick, so emotes advance from Player's
@Mixin(Player.class)
public abstract class MixinLegacyPlayerTick {
    @Inject(method = "tick", at = @At("RETURN"))
    private void polyplus$tickEmotes(CallbackInfo ci) {
        if ((Object) this instanceof AbstractClientPlayer player) player.polyplus$emoteController().tick(player);
    }
}
*///?}
