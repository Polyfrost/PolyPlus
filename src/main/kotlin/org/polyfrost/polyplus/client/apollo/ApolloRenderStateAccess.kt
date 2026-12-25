package org.polyfrost.polyplus.client.apollo

import java.util.UUID

/**
 * Added to entity render states (1.21.4+) so Apollo effects can tell which entity a state belongs to.
 */
interface ApolloRenderStateAccess {
    fun `polyplus$apolloEntityId`(): Int = throw AssertionError("implemented by a mixin")

    fun `polyplus$apolloUuid`(): UUID? = throw AssertionError("implemented by a mixin")

    fun `polyplus$setApolloEntity`(entityId: Int, uuid: UUID): Unit = throw AssertionError("implemented by a mixin")
}
