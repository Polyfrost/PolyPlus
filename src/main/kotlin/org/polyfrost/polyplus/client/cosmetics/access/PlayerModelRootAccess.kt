package org.polyfrost.polyplus.client.cosmetics.access

//? if > 1.8.9 {
import net.minecraft.client.model.geom.ModelPart
//?} else
//import net.minecraft.client.render.model.ModelPart

interface PlayerModelRootAccess {
    fun `polyplus$root`(): ModelPart = throw AssertionError("implemented by a mixin")

    //? if = 1.8.9 {
    /*fun `polyplus$resetPart`(part: ModelPart): Unit = throw AssertionError("implemented by a mixin")

    fun `polyplus$copyRest`(part: ModelPart, out: FloatArray): Unit = throw AssertionError("implemented by a mixin")

    fun `polyplus$markPosed`(): Unit = throw AssertionError("implemented by a mixin")

    fun `polyplus$resetPose`(): Unit = throw AssertionError("implemented by a mixin")
    *///?}
}
