package org.polyfrost.polyplus.mixin.client.apollo;

//? if >= 1.21.4 {
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.polyfrost.polyplus.client.apollo.ApolloRenderStateAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.UUID;

@Mixin(EntityRenderState.class)
public class MixinApolloEntityRenderState implements ApolloRenderStateAccess {
    @Unique
    private int polyplus$apolloEntityId;

    @Unique
    private UUID polyplus$apolloUuid;

    @Override
    public int polyplus$apolloEntityId() {
        return polyplus$apolloEntityId;
    }

    @Override
    public UUID polyplus$apolloUuid() {
        return polyplus$apolloUuid;
    }

    @Override
    public void polyplus$setApolloEntity(int entityId, UUID uuid) {
        polyplus$apolloEntityId = entityId;
        polyplus$apolloUuid = uuid;
    }
}
//?}
