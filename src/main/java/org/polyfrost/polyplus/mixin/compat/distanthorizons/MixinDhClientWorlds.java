package org.polyfrost.polyplus.mixin.compat.distanthorizons;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

//? if dh {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.seibel.distanthorizons.core.level.DhClientLevel;
import com.seibel.distanthorizons.core.level.DhClientServerLevel;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import org.polyfrost.polyplus.compat.distanthorizons.DhLobbyGuard;
*///?}

@Pseudo
@Mixin(targets = {
        "com.seibel.distanthorizons.core.world.DhClientWorld",
        "com.seibel.distanthorizons.core.world.DhClientServerWorld"
}, remap = false)
public abstract class MixinDhClientWorlds {
    //? if dh {
    /*@WrapMethod(
            method = {
                    "getOrLoadLevel(Lcom/seibel/distanthorizons/core/wrapperInterfaces/world/ILevelWrapper;)Lcom/seibel/distanthorizons/core/level/DhClientLevel;",
                    "getLevel(Lcom/seibel/distanthorizons/core/wrapperInterfaces/world/ILevelWrapper;)Lcom/seibel/distanthorizons/core/level/DhClientLevel;"
            },
            remap = false,
            require = 0,
            expect = 0
    )
    private @Nullable DhClientLevel polyplus$noLobbyClientLevel(ILevelWrapper level, Operation<DhClientLevel> original) {
        return DhLobbyGuard.isLobby(level) ? null : original.call(level);
    }

    @WrapMethod(
            method = "getOrLoadLevel(Lcom/seibel/distanthorizons/core/wrapperInterfaces/world/ILevelWrapper;)Lcom/seibel/distanthorizons/core/level/DhClientServerLevel;",
            remap = false,
            require = 0,
            expect = 0
    )
    private @Nullable DhClientServerLevel polyplus$noLobbyClientServerLevel(ILevelWrapper level, Operation<DhClientServerLevel> original) {
        return DhLobbyGuard.isLobby(level) ? null : original.call(level);
    }
    *///?}
}
