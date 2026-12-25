package org.polyfrost.polyplus.mixin.client;

import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.polyfrost.polyplus.client.ServerTabNameAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(PlayerInfo.class)
public class MixinPlayerInfo implements ServerTabNameAccess {
    @Unique
    private @Nullable Component polyplus$serverTabName;

    @Override
    public @Nullable Component polyplus$serverTabName() {
        return polyplus$serverTabName;
    }

    @Override
    public void polyplus$setServerTabName(@Nullable Component name) {
        polyplus$serverTabName = name;
    }
}
