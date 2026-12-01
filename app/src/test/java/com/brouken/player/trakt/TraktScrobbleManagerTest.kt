package com.brouken.player.trakt

import org.junit.Assert.assertEquals
import org.junit.Test

class TraktScrobbleManagerTest {
    @Test
    fun `async IMDB update cannot overwrite an explicit identifier`() {
        val resolved = TraktScrobbleManager.resolveImdbId(
            current = "tt1760454",
            incoming = "tt10882950",
            explicit = true
        )

        assertEquals("tt1760454", resolved)
    }

    @Test
    fun `async IMDB update fills a missing identifier`() {
        val resolved = TraktScrobbleManager.resolveImdbId(
            current = null,
            incoming = "tt10882950",
            explicit = false
        )

        assertEquals("tt10882950", resolved)
    }

    @Test
    fun `async IMDB update does not clear an existing identifier`() {
        val resolved = TraktScrobbleManager.resolveImdbId(
            current = "tt1760454",
            incoming = null,
            explicit = false
        )

        assertEquals("tt1760454", resolved)
    }
}