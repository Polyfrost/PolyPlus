package org.polyfrost.polyplus.server.apollo

import kotlinx.serialization.json.JsonObject

/** Decoders for `lunarclient.apollo.common.v1` types shared by several modules. */
internal object ApolloTypes {
    /** `common.v1.Color`: one int32 holding ARGB, as `java.awt.Color.getRGB()` gives it. */
    fun readColor(reader: ProtoReader): Int {
        var argb = 0
        reader.forEachField { number, tag -> if (number == 1) argb = reader.int32() else reader.skip(tag) }
        return argb
    }

    fun color(json: JsonObject?): Int = json?.int("color") ?: 0
}
