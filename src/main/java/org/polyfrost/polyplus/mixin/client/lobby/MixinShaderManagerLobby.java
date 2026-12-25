package org.polyfrost.polyplus.mixin.client.lobby;

//? if >= 1.21.4 {
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.polyfrost.polyplus.client.lobby.LobbySky;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//? if >= 1.21.10 && < 26.3 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.shaders.ShaderType;
import org.polyfrost.polyplus.client.lobby.LobbyVulkanFlip;
*///?}

@Mixin(ShaderManager.class)
public class MixinShaderManagerLobby {
    @WrapWithCondition(method = "getPostChain", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ShaderManager;tryTriggerRecovery(Ljava/lang/Exception;)V"))
    private boolean polyplus$keepPacksOnLobbyFailure(ShaderManager manager, Exception exception, Identifier id) {
        return !LobbySky.ownsPostEffect(id);
    }

    //? if >= 1.21.11 && < 26.3 {
    /*@ModifyReturnValue(method = "getShader", at = @At("RETURN"))
    private @Nullable String polyplus$flipLobbyForVulkan(@Nullable String original, Identifier id, ShaderType type) {
        return LobbyVulkanFlip.patch(id.getNamespace(), id.getPath(), type == ShaderType.FRAGMENT, original);
    }
    *///?}
}
//?}
