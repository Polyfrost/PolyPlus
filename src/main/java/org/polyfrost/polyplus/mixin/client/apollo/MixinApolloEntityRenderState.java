package org.polyfrost.polyplus.mixin.client.apollo;

//? if >= 1.21.4 {
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.polyfrost.polyplus.client.apollo.ApolloRenderStateAccess;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.UUID;

@Mixin(EntityRenderState.class)
public class MixinApolloEntityRenderState implements ApolloRenderStateAccess {
    @Unique
    private int polyplus$apolloEntityId;

    @Unique
    private @Nullable UUID polyplus$apolloUuid;

    @Override
    public int polyplus$apolloEntityId() {
        return polyplus$apolloEntityId;
    }

    @Override
    public @Nullable UUID polyplus$apolloUuid() {
        return polyplus$apolloUuid;
    }

    @Override
    public void polyplus$setApolloEntity(int entityId, UUID uuid) {
        polyplus$apolloEntityId = entityId;
        polyplus$apolloUuid = uuid;
    }
}
//?}
