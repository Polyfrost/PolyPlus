package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.network.eos.EosFailureDiagnosis
import org.polyfrost.polyplus.client.network.eos.EosLowDescriptors

class EosLowDescriptorsTest {
    @Test
    fun `only a game close to the limit gives EOS low descriptors`() {
        assertFalse(EosLowDescriptors.nearLimit(700, 0))
        assertFalse(EosLowDescriptors.nearLimit(1000, 192))
        assertTrue(EosLowDescriptors.nearLimit(832, 0))
        assertTrue(EosLowDescriptors.nearLimit(1217, 192))
    }

    @Test
    fun `held descriptors are taken once and all given back`() {
        val before = EosFailureDiagnosis.openFileDescriptors()
        assumeTrue(before != null)
        EosLowDescriptors.hold()
        EosLowDescriptors.hold()
        val holding = EosFailureDiagnosis.openFileDescriptors()!!
        EosLowDescriptors.release()
        val after = EosFailureDiagnosis.openFileDescriptors()!!

        assertTrue(holding - before!! in 150..250, "$before open files became $holding")
        assertTrue(after - before < 50, "$before open files became $after")
    }
}
