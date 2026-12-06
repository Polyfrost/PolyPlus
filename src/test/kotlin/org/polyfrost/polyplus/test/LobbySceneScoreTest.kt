package org.polyfrost.polyplus.test

import net.minecraft.core.BlockPos
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.lobby.LobbySceneScore
import org.polyfrost.polyplus.client.lobby.LobbySurvey
import kotlin.math.abs

class LobbySceneScoreTest {
    private fun island(radius: Int, land: Byte = LobbySurvey.NATURAL): LobbySurvey {
        val survey = LobbySurvey(BlockPos(0, 64, 0), -64)
        for (x in -LobbySurvey.RADIUS..LobbySurvey.RADIUS) {
            for (z in -LobbySurvey.RADIUS..LobbySurvey.RADIUS) {
                val index = survey.index(x, z)
                if (maxOf(abs(x), abs(z)) <= radius) {
                    survey.kind[index] = land
                    survey.ground[index] = 63
                    survey.top[index] = 63
                } else {
                    survey.kind[index] = LobbySurvey.VOID
                    survey.ground[index] = -65
                    survey.top[index] = -65
                }
            }
        }
        return survey
    }

    @Test
    fun `void far from the player is not reported as the edge`() {
        assertEquals(LobbySceneScore.Rejection.FLOODED, LobbySceneScore.judge(island(19, LobbySurvey.WATER)).rejection)
    }

    @Test
    fun `standing near the edge is still rejected`() {
        assertEquals(LobbySceneScore.Rejection.VOID, LobbySceneScore.judge(island(6)).rejection)
    }
}
