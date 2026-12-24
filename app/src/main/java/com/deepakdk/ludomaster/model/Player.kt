
package com.deepakdk.ludomaster.model

data class Player(
    val color: String,
    val pawns: MutableList<Pawn> = MutableList(4) { Pawn() }
) {
    val finishedPawnCount: Int
        get() = pawns.count { it.isFinished }

    val hasWon: Boolean
        get() = finishedPawnCount == pawns.size
}
