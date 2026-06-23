package pl.mankevich.core.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SeasonEpisodeExtTest {

    @Test
    fun formatSeasonAndEpisode_pads_to_two_digits() {
        assertEquals("S01E01", formatSeasonAndEpisode(1, 1))
        assertEquals("S12E34", formatSeasonAndEpisode(12, 34))
    }

    @Test
    fun formatSeasonAndEpisode_includes_only_present_parts() {
        assertEquals("S03", formatSeasonAndEpisode(3, null))
        assertEquals("E07", formatSeasonAndEpisode(null, 7))
        assertNull(formatSeasonAndEpisode(null, null))
    }

    @Test
    fun extract_reads_back_the_formatted_string() {
        assertEquals(2, "S02E05".extractSeason())
        assertEquals(5, "S02E05".extractEpisode())
        assertNull(null.extractSeason())
    }
}
