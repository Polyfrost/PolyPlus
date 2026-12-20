package org.polyfrost.polyplus.test

import net.minecraft.core.BlockPos
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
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

    @Test
    fun `flat lobby under a canopy reports the ceiling`() {
        val survey = island(LobbySurvey.RADIUS)
        survey.top.fill(70)
        assertEquals(LobbySceneScore.Rejection.CEILING, LobbySceneScore.judge(survey).rejection)
    }

    private fun builtLobby(seeInvisible: Boolean): LobbySurvey {
        val survey = LobbySurvey(BlockPos(0, 64, 0), 0)
        for (cellX in -LobbySurvey.RADIUS..LobbySurvey.RADIUS) {
            for (cellZ in -LobbySurvey.RADIUS..LobbySurvey.RADIUS) {
                val x = cellX * LobbySurvey.STEP
                val z = cellZ * LobbySurvey.STEP
                val column = { y: Int -> shape(x, y, z).let { if (seeInvisible && it == LobbySurvey.INVISIBLE) LobbySurvey.SOLID else it } }
                val index = survey.index(cellX, cellZ)
                val ground = LobbySurvey.surface(BUILD_TOP, 0, true, column)
                survey.ground[index] = ground
                survey.top[index] = maxOf(LobbySurvey.surface(BUILD_TOP, 0, false, column), ground)
                survey.block[index] = (x + z).mod(5)
                survey.kind[index] = when {
                    ground < 0 -> LobbySurvey.VOID
                    (x + z).mod(3) == 0 -> LobbySurvey.BUILT
                    else -> LobbySurvey.NATURAL
                }
            }
        }
        return survey
    }

    private fun shape(x: Int, y: Int, z: Int): Int {
        val inside = abs(x) <= LOBBY_HALF && abs(z) <= LOBBY_HALF
        val pillar = x.mod(12) == 0 && z.mod(12) == 0 && (x != 0 || z != 0)
        return when {
            !inside -> LobbySurvey.AIR
            y == BARRIER_CEILING -> LobbySurvey.INVISIBLE
            pillar && y in 64..70 -> LobbySurvey.SOLID
            pillar && y == 71 -> LobbySurvey.INVISIBLE
            y == 64 && (x + z).mod(4) == 0 -> LobbySurvey.SOLID
            y == 64 && (x - z).mod(6) == 0 -> LobbySurvey.DECOR
            y <= 63 -> LobbySurvey.SOLID
            else -> LobbySurvey.AIR
        }
    }

    @Test
    fun `invisible barriers over a built lobby are not ground`() {
        assertEquals(LobbySceneScore.Rejection.SMALL, LobbySceneScore.judge(builtLobby(seeInvisible = true)).rejection)
        assertNull(LobbySceneScore.judge(builtLobby(seeInvisible = false)).rejection)
    }

    private companion object {
        const val BUILD_TOP = 255
        const val LOBBY_HALF = 120
        const val BARRIER_CEILING = 100
    }
}
