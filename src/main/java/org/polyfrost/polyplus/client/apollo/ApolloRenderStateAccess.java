package org.polyfrost.polyplus.client.apollo;

import java.util.UUID;

/** Added to entity render states (1.21.4+) so Apollo effects can tell which entity a state belongs to. */
public interface ApolloRenderStateAccess {
    default int polyplus$apolloEntityId() {
        throw new AssertionError("implemented by a mixin");
    }

    default UUID polyplus$apolloUuid() {
        throw new AssertionError("implemented by a mixin");
    }

    default void polyplus$setApolloEntity(int entityId, UUID uuid) {
        throw new AssertionError("implemented by a mixin");
    }
}
