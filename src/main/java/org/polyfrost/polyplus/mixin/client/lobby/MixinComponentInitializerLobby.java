package org.polyfrost.polyplus.mixin.client.lobby;

//? if >= 26.1 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.resources.ResourceKey;
import org.polyfrost.polyplus.client.lobby.LobbyRegistries;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.core.component.DataComponentInitializers$InitializerEntry")
public abstract class MixinComponentInitializerLobby {
    @Shadow
    @Final
    private ResourceKey<?> key;

    @WrapMethod(method = "run")
    private void polyplus$skipBrokenInLobby(DataComponentMap.Builder components, HolderLookup.Provider context, Operation<Void> original) {
        try {
            original.call(components, context);
        } catch (RuntimeException e) {
            if (!LobbyRegistries.tolerateComponentFailure(this.key, e)) throw e;
        }
    }
}
//?}
