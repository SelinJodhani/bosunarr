package app.bosunarr.feature.torrent

import org.junit.Assert.assertEquals
import org.junit.Test

class TransmissionLabelsTest {
    @Test
    fun replacesOnlyTheCategoryLabel() {
        assertEquals(listOf("movies", "keep", "4k"), Transmission.withCategoryLabel(listOf("tv", "keep", "4k"), "movies"))
    }

    @Test
    fun addsCategoryWhenThereWasNone() {
        assertEquals(listOf("tv"), Transmission.withCategoryLabel(emptyList(), "tv"))
    }

    @Test
    fun clearingDropsOnlyTheCategory() {
        assertEquals(listOf("keep"), Transmission.withCategoryLabel(listOf("tv", "keep"), ""))
        assertEquals(emptyList<String>(), Transmission.withCategoryLabel(emptyList(), ""))
    }

    @Test
    fun doesNotDuplicateAnExistingLabel() {
        assertEquals(listOf("keep", "tv"), Transmission.withCategoryLabel(listOf("tv", "Keep", "tv"), "keep"))
        assertEquals(listOf("keep", "tv"), Transmission.withCategoryLabel(listOf("old", "KEEP", "tv"), "keep"))
    }
}
