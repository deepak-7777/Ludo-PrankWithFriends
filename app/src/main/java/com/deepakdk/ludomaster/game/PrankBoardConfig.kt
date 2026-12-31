package com.deepakdk.ludomaster.game

/**
 * Static board coordinates and rules used by PrankPage.
 * Keep these values unchanged unless the board layout itself changes.
 */
object PrankBoardConfig {
    val homePositions = arrayOf(
        arrayOf(
            0.134f to 0.131f,
            0.262f to 0.131f,
            0.134f to 0.260f,
            0.262f to 0.260f
        ),
        arrayOf(
            0.735f to 0.131f,
            0.863f to 0.131f,
            0.735f to 0.260f,
            0.863f to 0.260f
        ),
        arrayOf(
            0.735f to 0.731f,
            0.863f to 0.731f,
            0.735f to 0.860f,
            0.863f to 0.860f
        ),
        arrayOf(
            0.134f to 0.731f,
            0.262f to 0.731f,
            0.134f to 0.860f,
            0.262f to 0.860f
        )
    )

    val startOffsets = intArrayOf(0, 13, 26, 39)

    val safeCells = setOf(0, 8, 13, 21, 26, 34, 39, 47)

    val basePath = listOf(
        1 to 6,
        2 to 6,
        3 to 6,
        4 to 6,
        5 to 6,
        6 to 5,
        6 to 4,
        6 to 3,
        6 to 2,
        6 to 1,
        6 to 0,
        7 to 0,
        8 to 0,
        8 to 1,
        8 to 2,
        8 to 3,
        8 to 4,
        8 to 5,
        9 to 6,
        10 to 6,
        11 to 6,
        12 to 6,
        13 to 6,
        14 to 6,
        14 to 7,
        14 to 8,
        13 to 8,
        12 to 8,
        11 to 8,
        10 to 8,
        9 to 8,
        8 to 9,
        8 to 10,
        8 to 11,
        8 to 12,
        8 to 13,
        8 to 14,
        7 to 14,
        6 to 14,
        6 to 13,
        6 to 12,
        6 to 11,
        6 to 10,
        6 to 9,
        5 to 8,
        4 to 8,
        3 to 8,
        2 to 8,
        1 to 8,
        0 to 8,
        0 to 7,
        0 to 6
    )

    val homeLanes = arrayOf(
        // RED: left se center
        listOf(
            1 to 7, 2 to 7, 3 to 7,
            4 to 7, 5 to 7, 6 to 7
        ),

        // GREEN: top se center
        listOf(
            7 to 1, 7 to 2, 7 to 3,
            7 to 4, 7 to 5, 7 to 6
        ),

        // YELLOW: right se center
        listOf(
            13 to 7, 12 to 7, 11 to 7,
            10 to 7, 9 to 7, 8 to 7
        ),

        // BLUE: bottom se center
        listOf(
            7 to 13, 7 to 12, 7 to 11,
            7 to 10, 7 to 9, 7 to 8
        )
    )
}
