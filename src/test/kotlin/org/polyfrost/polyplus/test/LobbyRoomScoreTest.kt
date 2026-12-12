package org.polyfrost.polyplus.test

import net.minecraft.core.BlockPos
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.lobby.LobbyRoom
import org.polyfrost.polyplus.client.lobby.LobbySceneScore
import org.polyfrost.polyplus.client.lobby.LobbySceneScore.Rejection
import org.polyfrost.polyplus.client.lobby.LobbySurvey

class LobbyRoomScoreTest {
    private fun room(biome: String, light: Float, crafted: Boolean): LobbyRoom {
        val room = LobbyRoom(BlockPos(0, 64, 0), biome)
        for (x in -LobbyRoom.RADIUS..LobbyRoom.RADIUS) {
            for (z in -LobbyRoom.RADIUS..LobbyRoom.RADIUS) {
                val index = room.index(x, z)
                room.kind[index] = LobbySurvey.NATURAL
                room.floor[index] = 64
                room.headroom[index] = 8
                room.block[index] = (x + z) and 15
                room.light[index] = light
                room.crafted[index] = crafted
                room.beauty[index] = 2
            }
        }
        return room
    }

    @Test
    fun `a dimly lit cave is not too dark`() {
        val verdict = LobbySceneScore.judgeRoom(room("minecraft:lush_caves", 4f, false))
        assertEquals(LobbySceneScore.Profile.CAVE, verdict.profile)
        assertNotEquals(Rejection.DARK, verdict.rejection)
    }

    @Test
    fun `a pitch black cave is still too dark`() {
        assertEquals(Rejection.DARK, LobbySceneScore.judgeRoom(room("minecraft:lush_caves", 1f, false)).rejection)
    }

    @Test
    fun `a dimly lit room is still too dark`() {
        assertEquals(Rejection.DARK, LobbySceneScore.judgeRoom(room("minecraft:plains", 4f, true)).rejection)
    }
}
