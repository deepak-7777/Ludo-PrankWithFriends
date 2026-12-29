package com.deepakdk.ludomaster.game

import kotlin.random.Random

object DiceManager {
    fun rollDice(): Int = Random.nextInt(1, 7)
}
