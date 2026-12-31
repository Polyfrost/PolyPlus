package org.polyfrost.polyplus.client.party

import gg.sona.eos.EosPlatform
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType

interface EosRenderTap {
    fun interface Sink {
        fun accept(samples: ShortArray, frames: Int, channels: Int, rate: Int)
    }

    fun remove()

    companion object {
        private const val LWJGL_TAP = "org.polyfrost.polyplus.client.party.LwjglRenderTap"
        private const val FFM_TAP = "org.polyfrost.polyplus.client.party.FfmRenderTap"
        private const val FFM_JAVA = 22

        fun register(platform: EosPlatform, localUser: Long, room: String, sink: Sink): EosRenderTap {
            if (available(LWJGL_TAP)) return invoke(LWJGL_TAP, platform, localUser, room, sink)
            if (Runtime.version().feature() >= FFM_JAVA && available(FFM_TAP)) return invoke(FFM_TAP, platform, localUser, room, sink)
            throw UnsupportedOperationException("no way to receive EOS audio in this build")
        }

        private fun available(name: String): Boolean =
            try {
                Class.forName(name, false, EosRenderTap::class.java.classLoader)
                true
            } catch (_: ClassNotFoundException) {
                false
            } catch (_: LinkageError) {
                false
            }

        private fun invoke(name: String, platform: EosPlatform, localUser: Long, room: String, sink: Sink): EosRenderTap {
            val type = MethodType.methodType(EosRenderTap::class.java, EosPlatform::class.java, Long::class.javaPrimitiveType, String::class.java, Sink::class.java)
            val register = try {
                MethodHandles.publicLookup().findStatic(Class.forName(name), "register", type)
            } catch (error: ReflectiveOperationException) {
                throw UnsupportedOperationException("not available in this build", error)
            }
            return register.invokeWithArguments(platform, localUser, room, sink) as EosRenderTap
        }
    }
}
