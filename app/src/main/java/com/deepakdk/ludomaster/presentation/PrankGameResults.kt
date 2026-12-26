package com.deepakdk.ludomaster.presentation

import android.animation.ObjectAnimator
import android.content.Context.MODE_PRIVATE
import android.content.Intent
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.deepakdk.ludomaster.R
import com.deepakdk.ludomaster.game.GameStreakManager
import com.deepakdk.ludomaster.game.OnlinePrankRepository
import com.deepakdk.ludomaster.data.PlayerProgressManager

private const val RED = PrankPage.RED
private const val GREEN = PrankPage.GREEN
private const val YELLOW = PrankPage.YELLOW
private const val BLUE = PrankPage.BLUE
private const val HOME = PrankPage.HOME
private const val FINISH = PrankPage.FINISH

internal fun PrankPage.finishGame(player: Int) {
    if (isGameOver || player !in activePlayers) return
    if (player in finishedPlayers) return

    finishedPlayers.add(player)

    if (isTeamUpMode) {
        val team = teamForPlayer(player)

        if (isTeamComplete(team)) {
            isGameOver = true
            isRolling = false
            stopPawnHighlights()
            clearPawnSelection()
            updateDiceForCurrentPlayer()

            teammatesOf(player).forEach { teammate ->
                val king = kingViewForPlayer(teammate)
                king.setImageResource(R.drawable.king1)
                king.visibility = View.VISIBLE
                positionKing(teammate)
            }

            showResultPopup()
        } else {
            if (isOnlineMode) {
                playWinSound()
            }
            moveToNextPlayer()
        }

        return
    }

    val rank = finishedPlayers.size
    val kingView = kingViewForPlayer(player)

    when (rank) {
        1 -> kingView.setImageResource(R.drawable.king1)
        2 -> kingView.setImageResource(R.drawable.king2)
        3 -> kingView.setImageResource(R.drawable.king3)
    }

    if (rank <= 3) {
        kingView.visibility = View.VISIBLE
        positionKing(player)
        kingView.bringToFront()
    }

    if (finishedPlayers.size >= playerCount - 1) {
        isGameOver = true
        isRolling = false
        stopPawnHighlights()
        clearPawnSelection()
        updateDiceForCurrentPlayer()
        showResultPopup()
    } else {
        if (isOnlineMode) {
            playWinSound()
        }
        moveToNextPlayer()
    }
}

internal fun PrankPage.saveMyGameStats(rank: Int, won: Boolean) {

    if (gameStatsSaved) return

    val mode = when {
        isTeamUpMode -> "teamUp"
        playerCount == 2 -> "2p"
        playerCount == 3 -> "3p"
        else -> "4p"
    }

    // -----------------------------------------------------
    // ONLINE STATS -> FIREBASE REALTIME DATABASE
    // -----------------------------------------------------

    if (isOnlineMode) {

        val playerUid = com.google.firebase.auth.FirebaseAuth
            .getInstance()
            .currentUser
            ?.uid
            .orEmpty()

        if (playerUid.isBlank()) {
            android.util.Log.e(
                "ONLINE_PRANK_STATS",
                "Cannot save stats: Firebase user UID is missing"
            )
            return
        }

        if (onlineGameId.isBlank()) {
            android.util.Log.e(
                "ONLINE_PRANK_STATS",
                "Cannot save stats: onlineGameId is missing"
            )
            return
        }

        if (rank !in 1..playerCount) return

        gameStatsSaved = true

        OnlinePrankRepository().saveOnlinePlayerStats(
            gameId = onlineGameId,
            playerUid = playerUid,
            mode = mode,
            rank = rank,
            won = won,

            onComplete = { saved, error ->

                if (error != null) {
                    android.util.Log.e(
                        "ONLINE_PRANK_STATS",
                        "Online stats save failed",
                        error
                    )

                    runOnUiThread {
                        gameStatsSaved = false
                    }

                } else if (saved) {
                    val earnedXp = PlayerProgressManager.xpForRank(rank)

                    PlayerProgressManager.addXp(
                        applicationContext,
                        earnedXp
                    )
                } else {
                    android.util.Log.d(
                        "ONLINE_PRANK_STATS",
                        "This game result was already counted"
                    )
                }
            }
        )

        return
    }

    // -----------------------------------------------------
    // OFFLINE STATS -> SHARED PREFERENCES
    // -----------------------------------------------------

    gameStatsSaved = true

    val prefs = getSharedPreferences(
        "store_progress_guest",
        MODE_PRIVATE
    )

    val prefix = "prank_game_stats_${mode}_"

    val gamesPlayed = prefs.getInt("${prefix}gamesPlayed", 0)
    val gamesWon = prefs.getInt("${prefix}gamesWon", 0)
    val gamesLost = prefs.getInt("${prefix}gamesLost", 0)
    val firstPlace = prefs.getInt("${prefix}firstPlace", 0)
    val secondPlace = prefs.getInt("${prefix}secondPlace", 0)
    val thirdPlace = prefs.getInt("${prefix}thirdPlace", 0)

    prefs.edit().apply {

        putInt("${prefix}gamesPlayed", gamesPlayed + 1)

        putInt(
            "${prefix}gamesWon",
            gamesWon + if (won) 1 else 0
        )

        putInt(
            "${prefix}gamesLost",
            gamesLost + if (won) 0 else 1
        )

        putInt(
            "${prefix}firstPlace",
            firstPlace + if (rank == 1) 1 else 0
        )

        putInt(
            "${prefix}secondPlace",
            secondPlace + if (rank == 2) 1 else 0
        )

        putInt(
            "${prefix}thirdPlace",
            thirdPlace + if (rank == 3) 1 else 0
        )

        apply()
    }
    val earnedXp = PlayerProgressManager.xpForRank(rank)

    PlayerProgressManager.addXp(
        applicationContext,
        earnedXp
    )
}

internal fun PrankPage.showResultPopup() {
    if (resultPopupShown) return

    val winningTeamId = if (isTeamUpMode) {
        if (isOnlineMode && onlineWinnerColor != null) {
            teamForPlayer(onlineWinnerColor!!)
        } else {
            winningTeam()
        }
    } else {
        null
    }

    if (isTeamUpMode && winningTeamId == null) return

    resultPopupShown = true

    // Referral: Prank game successfully completed
    ReferralGameCompletion.recordEligibleGameCompleted(
        context = this,
        mode = "prank"
    )

    GameStreakManager.onGameCompleted(applicationContext)
    playResultSound()

    val root = LayoutInflater.from(this)
        .inflate(R.layout.dialog_game_result, null, false)

    val popup = root.findViewById<View>(R.id.resultPopup)

    popup.layoutParams = popup.layoutParams.apply {
        height = ViewGroup.LayoutParams.WRAP_CONTENT
    }

    val decor = window.decorView as ViewGroup

    decor.addView(
        root,
        ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    )

    resultPopupRoot = root

    val rowIds = listOf(
        R.id.rowPlayer1,
        R.id.rowPlayer2,
        R.id.rowPlayer3,
        R.id.rowPlayer4
    )

    val iconIds = listOf(
        R.id.iconPlayer1,
        R.id.iconPlayer2,
        R.id.iconPlayer3,
        R.id.iconPlayer4
    )

    val nameIds = listOf(
        R.id.txtPlayer1,
        R.id.txtPlayer2,
        R.id.txtPlayer3,
        R.id.txtPlayer4
    )

    val statusIds = listOf(
        R.id.statusPlayer1,
        R.id.statusPlayer2,
        R.id.statusPlayer3,
        R.id.statusPlayer4
    )

    val crownIds = listOf(
        R.id.crownPlayer1,
        R.id.crownPlayer2,
        R.id.crownPlayer3,
        R.id.crownPlayer4
    )

    val pawnImages = mapOf(
        RED to R.drawable.pawn_red,
        GREEN to R.drawable.pawn_green,
        YELLOW to R.drawable.pawn_yellow,
        BLUE to R.drawable.pawn_blue
    )

    val crownImages = listOf(
        R.drawable.king1,
        R.drawable.king2,
        R.drawable.king3
    )

    val winnerTeamTitle =
        root.findViewById<TextView>(R.id.txtWinnerTeam)

    val loserTeamTitle =
        root.findViewById<TextView>(R.id.txtLoserTeam)

    rowIds.forEach { rowId ->
        root.findViewById<View>(rowId).visibility = View.GONE
    }

    if (isTeamUpMode) {
        val teamId = winningTeamId ?: return

        val winningPlayers = when (teamId) {
            0 -> listOf(RED, YELLOW)
            1 -> listOf(GREEN, BLUE)
            else -> return
        }

        val losingPlayers = when (teamId) {
            0 -> listOf(GREEN, BLUE)
            1 -> listOf(RED, YELLOW)
            else -> return
        }

        val orderedWinners = winningPlayers.sortedWith(
            compareBy<Int> { player ->
                finishedPlayers.indexOf(player).let {
                    if (it == -1) Int.MAX_VALUE else it
                }
            }
        )

        winnerTeamTitle.text = "TEAM ${teamId + 1} — WINNER"
        loserTeamTitle.text =
            "TEAM ${if (teamId == 0) 2 else 1}"

        val displayPlayers = orderedWinners + losingPlayers

        displayPlayers.forEachIndexed { index, player ->
            val row = root.findViewById<View>(rowIds[index])
            val icon = root.findViewById<ImageView>(iconIds[index])
            val name = root.findViewById<TextView>(nameIds[index])
            val status = root.findViewById<TextView>(statusIds[index])
            val crown = root.findViewById<ImageView>(crownIds[index])

            row.visibility = View.VISIBLE
            icon.setImageResource(pawnImages.getValue(player))
            name.text = displayNameForPlayer(player)

            if (index < 2) {
                crown.visibility = View.VISIBLE
                crown.setImageResource(crownImages[index])

                status.text = "Winner"
                status.setTextColor(Color.rgb(255, 210, 28))
            } else {
                crown.visibility = View.GONE

                status.text = "Loser"
                status.setTextColor(Color.rgb(255, 100, 70))
            }
        }

        // Save personal result for the selected player's team.
        if (statsPlayerColor in winningPlayers) {
            saveMyGameStats(rank = 1, won = true)
        } else if (statsPlayerColor in losingPlayers) {
            saveMyGameStats(rank = 2, won = false)
        }

    } else {
        winnerTeamTitle.visibility = View.GONE
        loserTeamTitle.visibility = View.GONE
        val ranking = if (isOnlineMode && onlineWinnerColor != null) {
            val winner = onlineWinnerColor!!
            listOf(winner) +
                    // Players who completed the game.
                    finishedPlayers.filter {
                        it != winner &&
                                playerColorName(it) !in onlineDeactivatedColors
                    } +
                    // Other active players.
                    activePlayers.filter {
                        it != winner &&
                                it !in finishedPlayers &&
                                playerColorName(it) !in onlineDeactivatedColors
                    } +
                    // Players who left or were deactivated.
                    activePlayers.filter {
                        playerColorName(it) in onlineDeactivatedColors
                    }
        } else {
            finishedPlayers.toList() +
                    activePlayers.filter {
                        it !in finishedPlayers
                    }
        }
        val finalRanking = ranking.distinct().take(playerCount)

        // Save the current player's individual rank.
        val myRank = finalRanking.indexOf(statsPlayerColor) + 1

        if (myRank in 1..playerCount) {
            saveMyGameStats(
                rank = myRank,
                won = myRank == 1
            )
        }

        finalRanking.forEachIndexed { index, player ->
            val row = root.findViewById<View>(rowIds[index])
            val icon = root.findViewById<ImageView>(iconIds[index])
            val name = root.findViewById<TextView>(nameIds[index])
            val status = root.findViewById<TextView>(statusIds[index])
            val crown = root.findViewById<ImageView>(crownIds[index])

            row.visibility = View.VISIBLE
            icon.setImageResource(pawnImages.getValue(player))
            name.text = displayNameForPlayer(player)

            when {
                index == 0 -> {
                    crown.visibility = View.VISIBLE
                    crown.setImageResource(crownImages[0])

                    status.text = "Winner"
                    status.setTextColor(Color.rgb(255, 210, 28))
                }

                index == playerCount - 1 -> {
                    crown.visibility = View.INVISIBLE

                    status.text = "Loser"
                    status.setTextColor(Color.rgb(255, 100, 70))
                }

                else -> {
                    crown.visibility =
                        if (index < crownImages.size) {
                            View.VISIBLE
                        } else {
                            View.GONE
                        }

                    if (index < crownImages.size) {
                        crown.setImageResource(crownImages[index])
                    }

                    status.text = "${index + 1} Place"
                    status.setTextColor(Color.rgb(255, 210, 28))
                }
            }
        }
    }

    root.findViewById<Button>(R.id.btnMenu).setOnClickListener {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    val btnReplay = root.findViewById<Button>(R.id.btnReplay)
    if (isOnlineMode) {
        btnReplay.visibility = View.GONE
    } else {
        btnReplay.visibility = View.VISIBLE

        btnReplay.setOnClickListener {
            recreate()
        }
    }

    popup.post {
        popup.translationY = popup.height.toFloat()

        popup.animate()
            .translationY(0f)
            .setDuration(450L)
            .start()
    }
}

internal fun PrankPage.displayNameForPlayer(player: Int): String {
    val activeIndex = activePlayers.indexOf(player)

    val suppliedName = if (activeIndex >= 0) {
        playerNames.getOrNull(activeIndex)?.trim()
    } else {
        null
    }

    if (!suppliedName.isNullOrEmpty()) {
        return suppliedName
    }

    return when (player) {
        RED -> "Player 1"
        GREEN -> "Player 2"
        YELLOW -> if (playerCount == 2) "Player 2" else "Player 3"
        BLUE -> "Player 4"
        else -> "Player"
    }
}

internal fun PrankPage.positionTurnArrow(player: Int) {
    val dice = when (player) {
        RED -> redDice
        GREEN -> greenDice
        YELLOW -> yellowDice
        else -> blueDice
    }

    val parent = findViewById<FrameLayout>(R.id.gameOverlay)
    val density = resources.displayMetrics.density
    val gap = 3f * density

    parent.post {
        if (isFinishing || isDestroyed) return@post
        if (dice.width == 0 || dice.height == 0) {
            turnArrowPositionedForPlayer = -1
            return@post
        }
        if (turnArrow.width == 0 || turnArrow.height == 0) return@post

        val diceLocation = IntArray(2)
        val parentLocation = IntArray(2)

        dice.getLocationOnScreen(diceLocation)
        parent.getLocationOnScreen(parentLocation)

        val diceLeft = diceLocation[0] - parentLocation[0]
        val diceTop = diceLocation[1] - parentLocation[1]

        val arrowWidth = turnArrow.width.toFloat()
        val arrowHeight = turnArrow.height.toFloat()

        turnArrow.x = (
                diceLeft + dice.width / 2f - arrowWidth / 2f
                ).coerceIn(
                0f,
                (parent.width - arrowWidth).coerceAtLeast(0f)
            )

        turnArrow.y = when (player) {
            RED -> diceTop - arrowHeight - gap
            GREEN -> diceTop - arrowHeight - gap
            YELLOW -> diceTop + dice.height + gap
            BLUE -> diceTop + dice.height + gap
            else -> diceTop - arrowHeight - gap
        }.coerceIn(
            0f,
            (parent.height - arrowHeight).coerceAtLeast(0f)
        )

        turnArrow.rotation = when (player) {
            RED, GREEN -> 270f
            YELLOW, BLUE -> 90f
            else -> 0f
        }

        turnArrow.visibility = View.VISIBLE
        turnArrow.bringToFront()
    }
}

internal fun PrankPage.updateTurnArrow() {
    if (
        isGameOver ||
        isRolling ||
        !isBoardInitialized ||
        (isOnlineMode && onlineAwaitingPawnSelection) ||
        currentPlayer !in activePlayers ||
        currentPlayer in finishedPlayers ||
        (isOnlineMode && currentPlayer != statsPlayerColor)
    ) {
        turnArrowAnimator?.cancel()
        turnArrowAnimator = null

        turnArrow.animate().cancel()
        turnArrow.alpha = 1f
        turnArrow.visibility = View.GONE

        turnArrowPositionedForPlayer = -1
        return
    }

    if (turnArrowPositionedForPlayer != currentPlayer) {

        turnArrowAnimator?.cancel()
        turnArrowAnimator = null

        turnArrow.animate().cancel()
        turnArrow.alpha = 1f

        turnArrowPositionedForPlayer = currentPlayer
        positionTurnArrow(currentPlayer)
    }

    turnArrow.visibility = View.VISIBLE
    turnArrow.bringToFront()

    // Do not restart an already running blink animation.
    if (turnArrowAnimator?.isRunning == true) {
        return
    }

    turnArrowAnimator?.cancel()

    turnArrowAnimator = ObjectAnimator.ofFloat(
        turnArrow,
        View.ALPHA,
        1f,
        0.25f,
        1f
    ).apply {
        duration = 700L
        repeatCount = ObjectAnimator.INFINITE
        repeatMode = ObjectAnimator.RESTART
        interpolator = AccelerateDecelerateInterpolator()
        start()
    }
}