package com.deepakdk.ludomaster.game

import com.deepakdk.ludomaster.utils.Constants

object BoardPath {
    const val TRACK_SIZE = 52
    const val FINISH_POSITION = 57

    val startOffsets = mapOf(
        Constants.RED to 0,
        Constants.GREEN to 13,
        Constants.BLUE to 39,
        Constants.YELLOW to 26
    )

    val safeCells = setOf(
        0, 8, 13, 21, 26, 34, 39, 47
    )

    fun getStartOffset(player: Int): Int {
        return startOffsets[player]
            ?: throw IllegalArgumentException("Invalid player: $player")
    }

    fun getGlobalTrackPosition(
        player: Int,
        pawnPosition: Int
    ): Int? {
        if (pawnPosition !in 0 until TRACK_SIZE) return null

        return (getStartOffset(player) + pawnPosition) % TRACK_SIZE
    }

    fun isSafeCell(globalPosition: Int): Boolean {
        return globalPosition in safeCells
    }

    fun canFinish(
        currentPosition: Int,
        diceValue: Int
    ): Boolean {
        if (currentPosition !in 0..56) return false

        return currentPosition + diceValue == FINISH_POSITION
    }
}
