package org.polyfrost.polyplus.client

import net.minecraft.network.chat.Component as VanillaComponent

interface ServerTabNameAccess {
    fun `polyplus$serverTabName`(): VanillaComponent? = throw AssertionError("implemented by a mixin")

    fun `polyplus$setServerTabName`(name: VanillaComponent?): Unit = throw AssertionError("implemented by a mixin")
}
