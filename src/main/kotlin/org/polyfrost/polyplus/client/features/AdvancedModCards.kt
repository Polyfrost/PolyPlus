@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.features

import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.ModCardType
import org.polyfrost.oneconfig.api.ui.v1.ModCardTypes

object AdvancedModCards {
    private val logger = LogManager.getLogger("PolyPlus/AdvancedModCards")

    private const val PIVOT = "skyboxify"

    private val TYPE = ModCardType(
        id = "polyplus:advanced",
        title = "Advanced",
        icon = "settings",
        priority = 50,
        collapsedByDefault = true,
    )

    // assignAll only adds, so a fetched order that moves a mod above the pivot must unassign it
    private var assigned = emptyList<String>()

    fun initialize() {
        val order = DefaultModOrder.defaultOrder()
        val pivot = order.indexOf(PIVOT)
        val ids = if (pivot < 0) emptyList() else order.drop(pivot)
        (assigned - ids.toSet()).forEach(ModCardTypes::unassign)
        assigned = ids
        if (pivot < 0) {
            logger.warn("'{}' is missing from the mod order, skipping the advanced group", PIVOT)
            return
        }

        ModCardTypes.register(TYPE)
        ModCardTypes.assignAll(TYPE.id, *ids.toTypedArray())
        logger.info("Marked {} mods as advanced", ids.size)
    }
}
