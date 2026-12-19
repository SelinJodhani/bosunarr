package app.bosunarr.feature.services

import app.bosunarr.net.AppJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JellyfinInfoTest {
    private fun info(json: String) = AppJson.decodeFromString(JfInfo.serializer(), json)

    @Test
    fun osFallsBackWhenTheDisplayNameIsBlankOrMissing() {
        assertEquals("Linux", info("""{"OperatingSystemDisplayName":"","OperatingSystem":"Linux"}""").osLabel)
        assertEquals("Linux", info("""{"OperatingSystem":"Linux"}""").osLabel)
        assertEquals("Ubuntu 24.04", info("""{"OperatingSystemDisplayName":"Ubuntu 24.04","OperatingSystem":"Linux"}""").osLabel)
        assertNull(info("""{"OperatingSystemDisplayName":" ","OperatingSystem":null}""").osLabel)
    }
}
