@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.polyfrost.compose.minecraft.mc.McHeadStyle
import org.polyfrost.compose.minecraft.mc.McPlayerFace
import org.polyfrost.compose.minecraft.mc.McPlayerFaces
import org.polyfrost.compose.render.outerBorder
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.components.PlayerHead
import org.polyfrost.polyplus.client.gui.lobbyshell.headShape
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.util.UUID

@Composable
internal fun PlayerFace(
    playerId: UUID?,
    size: Dp,
    modifier: Modifier = Modifier,
    name: String? = null,
    shape: Shape = headShape(size),
    contentDescription: String? = name,
    ring: Color? = null,
) {
    if (playerId == null || McPlayerFaces.revision.let { McPlayerFaces.layers(playerId) } == null) {
        PlayerHead(playerId, size, if (ring == null) modifier else modifier.outerBorder(RING_WIDTH, ring, shape), name, shape, contentDescription)
        return
    }
    val described = if (contentDescription == null) modifier else modifier.semantics {
        this.contentDescription = contentDescription
        role = Role.Image
    }
    val overridden = ClientPlatform.displaySkinLayers(playerId)
    if (overridden != null) McPlayerFace(overridden, McHeadStyle.LAYERED, described, size, shape = shape, ring = ring, ringWidth = RING_WIDTH)
    else McPlayerFace(playerId, McHeadStyle.LAYERED, described, size, shape = shape, ring = ring, ringWidth = RING_WIDTH)
}

private val RING_WIDTH = 1.dp
