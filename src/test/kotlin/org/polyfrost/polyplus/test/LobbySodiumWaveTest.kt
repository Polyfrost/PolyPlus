package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.lobby.LobbySodiumWave

class LobbySodiumWaveTest {
    @Test
    fun `patches the Sodium 0_9_4 terrain vertex shader`() {
        val anchor = "vec3 position = (_vert_position + translation) - u_CameraOffset;"
        val source = """
            #version 330
            layout(location = 0) out vec4 v_Color;
            void main() {
                vec3 translation = u_RegionOffset;
                $anchor
                gl_Position = vec4(position, 1.0);
            }
        """.trimIndent()

        val patched = LobbySodiumWave.patchVertex(source, LobbySodiumWave.Flavour.PIPELINE).orEmpty()

        // the wave has to move the camera-relative position before it is projected
        val wave = patched.indexOf("position = polyplus_lobbyWave(position);")
        assertTrue(patched.indexOf(anchor) in 0..<wave && wave < patched.indexOf("gl_Position"), patched)
    }
}
