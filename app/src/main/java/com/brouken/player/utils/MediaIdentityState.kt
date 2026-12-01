package com.brouken.player.utils

/** Guards asynchronous identification results from overwriting newer media. */
class MediaIdentityState {
    private var generation = 0

    fun reset(): Int = ++generation

    fun currentGeneration(): Int = generation

    fun accepts(resultGeneration: Int): Boolean = resultGeneration == generation
}
