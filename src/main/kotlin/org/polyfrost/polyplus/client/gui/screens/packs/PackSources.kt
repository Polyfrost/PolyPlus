package org.polyfrost.polyplus.client.gui.screens.packs

import java.nio.file.Path
//? if > 1.8.9 {
import net.minecraft.server.packs.FilePackResources
import net.minecraft.server.packs.PathPackResources
import net.minecraft.server.packs.repository.Pack
import net.minecraft.server.packs.FilePackResources.FileResourcesSupplier
import net.minecraft.server.packs.PathPackResources.PathResourcesSupplier

internal object PackSources {
    fun pathOf(pack: Pack): Path? = runCatching {
        when (val supplier = pack.resources) {
            is PathPackResources.PathResourcesSupplier -> supplier.content
            is FilePackResources.FileResourcesSupplier -> supplier.content?.toPath()
            else -> null
        }
    }.getOrNull()
}
//?}
