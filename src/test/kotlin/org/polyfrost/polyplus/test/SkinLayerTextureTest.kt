package org.polyfrost.polyplus.test

//? if > 1.8.9 {
import com.mojang.authlib.GameProfile
import com.mojang.blaze3d.platform.NativeImage
import net.minecraft.resources.Identifier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.onboarding.live.SkinLayerTexture
import java.util.UUID

class SkinLayerTextureTest {
    private val id = Identifier.fromNamespaceAndPath("polyplus", "preview")
    private val profile = GameProfile(UUID.randomUUID(), "Preview")

    @Test
    fun `older versions return the texture directly`() {
        val texture = SkinLayerTexture(Direct::class.java, SkullSettings::class.java)
        texture.read(id, profile).use { image -> assertEquals(1, image?.width) }
    }

    @Test
    fun `the current API receives the player and unwraps the skin once loaded`() {
        val texture = SkinLayerTexture(Wrapped::class.java, SkullSettings::class.java)
        assertNull(texture.read(id, profile))
        NativeImage(1, 1, true).use { image ->
            Wrapped.image = image
            try {
                assertSame(image, texture.read(id, profile))
                assertSame(profile, Wrapped.player)
            } finally {
                Wrapped.image = null
            }
        }
    }

    class SkullSettings

    object Direct {
        @JvmStatic
        fun getTexture(id: Identifier, settings: SkullSettings?): NativeImage {
            check(id.path == "preview" && settings == null)
            return NativeImage(1, 1, true)
        }
    }

    class Response(private val image: NativeImage?) {
        fun skin(): NativeImage? = image
    }

    object Wrapped {
        var image: NativeImage? = null
        var player: GameProfile? = null

        @JvmStatic
        fun getTexture(id: Identifier, profile: GameProfile, settings: SkullSettings?): Response {
            check(id.path == "preview" && settings == null)
            player = profile
            return Response(image)
        }
    }
}
//?}
