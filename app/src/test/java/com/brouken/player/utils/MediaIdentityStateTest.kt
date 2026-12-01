package com.brouken.player.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaIdentityStateTest {
    @Test
    fun `switching media invalidates prior asynchronous resolution`() {
        val state = MediaIdentityState()
        val movieGeneration = state.currentGeneration()

        state.reset() // user switches from the movie to a TV episode

        assertFalse(state.accepts(movieGeneration))
        assertTrue(state.accepts(state.currentGeneration()))
    }
}
