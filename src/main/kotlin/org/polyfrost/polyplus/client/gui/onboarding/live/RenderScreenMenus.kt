package org.polyfrost.polyplus.client.gui.onboarding.live

//? if >= 26.1 {
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.LoadingOverlay
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.renderer.Panorama
import net.minecraft.network.chat.Component
import net.minecraft.server.packs.resources.ReloadInstance
import org.polyfrost.polyplus.client.lobby.LobbyScene
import java.util.concurrent.CompletableFuture
import java.util.function.BooleanSupplier

/** The real vanilla title screen, drawn over the preview's own panorama instead of the game's */
internal class RenderScreenTitle(private val panorama: Panorama) : TitleScreen(false) {
    //~ if >= 26.4 'graphics: GuiGraphicsExtractor, a: Float' -> 'graphics: GuiGraphicsExtractor'
    override fun extractPanorama(graphics: GuiGraphicsExtractor) {
        panorama.extractInto(graphics, width, height)
    }

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit
}

internal class RenderScreenBackdrop(private val panorama: Panorama) : Screen(Component.empty()) {
    //~ if >= 26.4 'graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float' -> 'graphics: GuiGraphicsExtractor'
    override fun extractBackground(graphics: GuiGraphicsExtractor) {
        panorama.extractInto(graphics, width, height)
    }

    //~ if >= 26.4 'graphics: GuiGraphicsExtractor, a: Float' -> 'graphics: GuiGraphicsExtractor'
    override fun extractPanorama(graphics: GuiGraphicsExtractor) {
        panorama.extractInto(graphics, width, height)
    }

    override fun extractBlurredBackground(graphics: GuiGraphicsExtractor) = Unit

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit
}

internal class RenderScreenLoading : Screen(Component.empty()) {
    private val overlay = LoadingOverlay(Minecraft.getInstance(), StuckReload, {}, false).also {
        LobbyScene.noteReload(BooleanSupplier { true })
    }

    //~ if >= 26.4 'graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float' -> 'graphics: GuiGraphicsExtractor'
    override fun extractBackground(graphics: GuiGraphicsExtractor) = Unit

    //~ if >= 26.4 'graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float' -> 'graphics: GuiGraphicsExtractor'
    override fun extractRenderState(graphics: GuiGraphicsExtractor) {
        //~ if >= 26.4 'overlay.extractRenderState(graphics, mouseX, mouseY, a)' -> 'overlay.extractRenderState(graphics)'
        overlay.extractRenderState(graphics)
    }

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit

    private object StuckReload : ReloadInstance {
        private val never = CompletableFuture<Unit>()

        override fun done(): CompletableFuture<*> = never

        override fun getActualProgress(): Float = PROGRESS
    }

    private companion object {
        const val PROGRESS = 0.6f
    }
}
//?}
