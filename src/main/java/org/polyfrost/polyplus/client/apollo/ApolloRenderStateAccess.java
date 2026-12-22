package org.polyfrost.polyplus.client.apollo;

import java.util.UUID;

/** Added to entity render states (1.21.4+) so Apollo effects can tell which entity a state belongs to. */
public interface ApolloRenderStateAccess {
    int polyplus$apolloEntityId();

    UUID polyplus$apolloUuid();

    void polyplus$setApolloEntity(int entityId, UUID uuid);
}
