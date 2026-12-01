package com.brouken.player.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaIdentificationTest {
    @Test
    fun `Generation P explicit IMDB is preserved and is not an episode`() {
        val parsed = MediaIdentification.parse("Generation P (2011) [tt1760454]")

        assertEquals("tt1760454", parsed.imdbId)
        assertEquals("Generation P", parsed.title)
        assertEquals(2011, parsed.year)
        assertNull(parsed.season)
        assertNull(parsed.episode)
        assertEquals(MediaIdentification.Type.UNKNOWN, parsed.typeHint)
    }

    @Test
    fun `movie filename without IMDB does not invent episode one`() {
        val parsed = MediaIdentification.parse("Dune.Part.Two.2024.1080p.WEB-DL.mkv")

        assertNull(parsed.imdbId)
        assertNull(parsed.season)
        assertNull(parsed.episode)
    }

    @Test
    fun `explicit S01E01 markers identify series episode`() {
        val parsed = MediaIdentification.parse("Example.Show.S01E01.1080p.mkv")

        assertEquals(1, parsed.season)
        assertEquals(1, parsed.episode)
        assertEquals(MediaIdentification.Type.SERIES, parsed.typeHint)
    }

    @Test
    fun `externally supplied TorrServer title is parsed instead of streaming URL`() {
        val streamingUrl = "http://torrserver.local/stream/opaque-id.mkv"
        val suppliedTitle = "Generation P (2011) [tt1760454]"

        assertNull(MediaIdentification.explicitImdbId(streamingUrl))
        assertEquals("tt1760454", MediaIdentification.parse(suppliedTitle).imdbId)
    }

    @Test
    fun `IMDB regex accepts seven through ten digits only`() {
        assertEquals("tt1234567", MediaIdentification.explicitImdbId("[tt1234567]"))
        assertEquals("tt1234567890", MediaIdentification.explicitImdbId("TT1234567890"))
        assertNull(MediaIdentification.explicitImdbId("tt123456"))
        assertNull(MediaIdentification.explicitImdbId("tt12345678901"))
    }
}
