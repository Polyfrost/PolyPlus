package org.polyfrost.polyplus.mixin.client.access;

//? if > 1.8.9 {
import com.mojang.authlib.minecraft.UserApiService;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PlayerSocialManager.class)
public interface PlayerSocialManagerAccessor {
    @Mutable
    @Accessor("service")
    void polyplus$setService(UserApiService service);
}
//?}
