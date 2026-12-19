package app.bosunarr.feature.server

import org.junit.Assert.assertTrue
import org.junit.Test

class OverviewScriptTest {
    @Test
    fun dfIsBoundedSoAStaleMountCannotHangTheOverview() {
        val s = overviewScript(twoSamples = false)
        assertTrue(s.contains("timeout -s KILL 5"))
        // The script still ends with its terminator and has the df section before it.
        assertTrue(s.indexOf("@@df") in 0 until s.indexOf("@@end"))
    }

    @Test
    fun aTimedOutDfIsNotRetriedWithoutTheFilters() {
        val s = overviewScript(twoSamples = true)
        assertTrue(s.contains("-ne 124") && s.contains("-ne 137"))
    }
}
