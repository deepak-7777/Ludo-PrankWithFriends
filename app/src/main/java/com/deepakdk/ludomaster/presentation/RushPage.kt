package com.deepakdk.ludomaster.presentation

import android.animation.ObjectAnimator
import android.app.Dialog
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.deepakdk.ludomaster.R
import com.deepakdk.ludomaster.game.DiceManager
import android.view.animation.AccelerateDecelerateInterpolator
import com.deepakdk.ludomaster.game.GameStreakManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.deepakdk.ludomaster.data.PlayerProgressManager

class RushPage : AppCompatActivity() {

    private lateinit var board: ImageView
    private lateinit var redPawn: ImageView
    private lateinit var greenPawn: ImageView
    private lateinit var yellowPawn: ImageView
    private lateinit var bluePawn: ImageView
    private lateinit var redDice: ImageView
    private lateinit var greenDice: ImageView
    private lateinit var yellowDice: ImageView
    private lateinit var blueDice: ImageView
    private lateinit var menuButton: ImageButton
    private lateinit var turnArrow: ImageView
    private lateinit var redPanel: View
    private lateinit var greenPanel: View
    private lateinit var yellowPanel: View
    private lateinit var bluePanel: View
    private val handler = Handler(Looper.getMainLooper())
    private var turnArrowAnimator: ObjectAnimator? = null
    private lateinit var soundPool: SoundPool
    private val loadedSoundIds = mutableSetOf<Int>()
    private var soundEnabled = true
    private var diceRollSoundId = 0
    private var pawnMoveSoundId = 0
    private var winSoundId = 0
    private var resultSoundId = 0
    private var pawnCaptureSoundId = 0
    private var safeCellSoundId = 0
    private var gameMenuDialog: Dialog? = null
    private var playerCount = 4
    private var playerNames = arrayListOf<String>()
    private var currentPlayer = RED
    private var isRolling = false
    private var isGameOver = false
    private var consecutiveSixes = 0
    private var lastDiceValue = 0
    private var capturedThisTurn = false
    private var resultPopupShown = false
    private var finishedPlayer = -1
    private val positions = IntArray(4) { 0 }
    private val activePlayers: List<Int>
        get() = when (playerCount) {
            2 -> listOf(RED, YELLOW)
            3 -> listOf(RED, GREEN, YELLOW)
            else -> listOf(RED, GREEN, YELLOW, BLUE)
        }

    private val diceImages = intArrayOf(
        R.drawable.dice_1,
        R.drawable.dice_2,
        R.drawable.dice_3,
        R.drawable.dice_4,
        R.drawable.dice_5,
        R.drawable.dice_6
    )
    private val rollingDiceFrames = intArrayOf(
        R.drawable.rolling_01,
        R.drawable.rolling_02,
        R.drawable.rolling_03,
        R.drawable.rolling_04,
        R.drawable.rolling_05,
        R.drawable.rolling_06,
        R.drawable.rolling_07,
        R.drawable.rolling_08
    )
    private val startOffsets = intArrayOf(
        0, 13, 26, 39
    )
    private val safeCells = setOf(
        0, 8, 13, 21, 26, 34, 39, 47
    )
    private val basePath = listOf(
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
    private val homeLanes = arrayOf(
        // RED
        listOf(
            1 to 7, 2 to 7, 3 to 7,
            4 to 7, 5 to 7, 6 to 7
        ),

        // GREEN
        listOf(
            7 to 1, 7 to 2, 7 to 3,
            7 to 4, 7 to 5, 7 to 6
        ),

        // YELLOW
        listOf(
            13 to 7, 12 to 7, 11 to 7,
            10 to 7, 9 to 7, 8 to 7
        ),

        // BLUE
        listOf(
            7 to 13, 7 to 12, 7 to 11,
            7 to 10, 7 to 9, 7 to 8
        )
    )

    private val trackPaths = Array(4) {
        mutableListOf<Pair<Float, Float>>()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_rush_page)

        playerCount = intent
            .getIntExtra("PLAYER_COUNT", 4)
            .coerceIn(2, 4)

        playerNames = intent
            .getStringArrayListExtra("PLAYER_NAMES")
            ?: arrayListOf()

        bindViews()
        initializeSound()
        setupDiceClicks()
        setupMenu()
        setupTransparentStatusBar()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    showGameMenu()
                }
            }
        )

        board.post {
            if (isDestroyed || isFinishing) return@post

            createAllPaths()
            placeAllPawnsAtStartingCells()
            applyPlayerVisibility()
            positionPlayerPanels()
            setupInitialTurn()
        }
    }

    private fun bindViews() {
        board = findViewById(R.id.ludoBoard)

        redPawn = findViewById(R.id.redPawn)
        greenPawn = findViewById(R.id.greenPawn)
        yellowPawn = findViewById(R.id.yellowPawn)
        bluePawn = findViewById(R.id.bluePawn)

        redDice = findViewById(R.id.redDice)
        greenDice = findViewById(R.id.greenDice)
        yellowDice = findViewById(R.id.yellowDice)
        blueDice = findViewById(R.id.blueDice)

        menuButton = findViewById(R.id.menuButton)
        turnArrow = findViewById(R.id.turnArrow)

        redPanel = findViewById(R.id.redPanel)
        greenPanel = findViewById(R.id.greenPanel)
        yellowPanel = findViewById(R.id.yellowPanel)
        bluePanel = findViewById(R.id.bluePanel)
    }

    private fun pawnForPlayer(player: Int): ImageView {
        return when (player) {
            RED -> redPawn
            GREEN -> greenPawn
            YELLOW -> yellowPawn
            else -> bluePawn
        }
    }

    private fun diceForPlayer(player: Int): ImageView {
        return when (player) {
            RED -> redDice
            GREEN -> greenDice
            YELLOW -> yellowDice
            else -> blueDice
        }
    }

    private fun panelForPlayer(player: Int): View {
        return when (player) {
            RED -> redPanel
            GREEN -> greenPanel
            YELLOW -> yellowPanel
            else -> bluePanel
        }
    }

    private fun createAllPaths() {
        if (basePath.size != 52) return

        for (player in 0..3) {
            trackPaths[player].clear()

            val outerRoute = List(51) { index ->
                basePath[
                    (startOffsets[player] + index) % basePath.size
                ]
            }

            val fullRoute = outerRoute + homeLanes[player]
            val cell = board.width / 15f

            fullRoute.forEach { coordinate ->
                val x = board.x +
                        coordinate.first * cell +
                        cell / 2f -
                        pawnForPlayer(player).width / 2f

                val y = board.y +
                        coordinate.second * cell +
                        cell / 2f -
                        pawnForPlayer(player).height / 2f

                trackPaths[player].add(x to y)
            }
        }
    }


    private fun placeAllPawnsAtStartingCells() {
        for (player in 0..3) {
            positions[player] = 0
            placePawnAtStartingCell(player)
        }
    }

    private fun placePawnAtStartingCell(player: Int) {
        val pawn = pawnForPlayer(player)

        pawn.animate().cancel()

        val target = trackPaths[player][0]

        pawn.x = target.first
        pawn.y = target.second

        pawn.rotation = 0f
        pawn.alpha = 1f
        pawn.scaleX = 1f
        pawn.scaleY = 1f

        pawn.isClickable = false
        pawn.isEnabled = true
        pawn.setOnClickListener(null)
    }


    private fun applyPlayerVisibility() {
        for (player in 0..3) {

            val active = player in activePlayers

            pawnForPlayer(player).visibility =
                if (active) View.VISIBLE else View.GONE

            panelForPlayer(player).visibility =
                if (active) View.VISIBLE else View.GONE

            diceForPlayer(player).visibility = View.INVISIBLE

            diceForPlayer(player).isClickable = false
            diceForPlayer(player).isEnabled = false
        }
    }

    private fun positionPlayerPanels() {
        val overlay = findViewById<FrameLayout>(R.id.gameOverlay)
        val density = resources.displayMetrics.density

        val gap = 6f * density
        val sideMargin = 8f * density

        val screenWidth = overlay.width.toFloat()
        val screenHeight = overlay.height.toFloat()

        val boardLeft = board.x
        val boardTop = board.y

        val boardRight = boardLeft + board.width
        val boardBottom = boardTop + board.height

        fun placePanel(panel: View, x: Float, y: Float) {
            val maxX = (
                    screenWidth - panel.width - sideMargin
                    ).coerceAtLeast(sideMargin)

            val maxY = (
                    screenHeight - panel.height - sideMargin
                    ).coerceAtLeast(sideMargin)

            panel.x = x.coerceIn(sideMargin, maxX)
            panel.y = y.coerceIn(sideMargin, maxY)
        }

        placePanel(
            redPanel,
            boardLeft,
            boardTop - redPanel.height - gap
        )

        placePanel(
            greenPanel,
            boardRight - greenPanel.width,
            boardTop - greenPanel.height - gap
        )

        placePanel(
            bluePanel,
            boardLeft,
            boardBottom + gap
        )

        placePanel(
            yellowPanel,
            boardRight - yellowPanel.width,
            boardBottom + gap
        )
    }

    private fun setupInitialTurn() {
        currentPlayer = RED
        consecutiveSixes = 0

        updateDiceForCurrentPlayer()
    }

    private fun canRoll(player: Int): Boolean {
        return !isGameOver &&
                !isRolling &&
                player in activePlayers &&
                player == currentPlayer
    }

    private fun setupDiceClicks() {
        redDice.setOnClickListener {
            if (canRoll(RED)) {
                rollDiceAnimation(redDice, RED)
            }
        }

        greenDice.setOnClickListener {
            if (canRoll(GREEN)) {
                rollDiceAnimation(greenDice, GREEN)
            }
        }

        yellowDice.setOnClickListener {
            if (canRoll(YELLOW)) {
                rollDiceAnimation(yellowDice, YELLOW)
            }
        }

        blueDice.setOnClickListener {
            if (canRoll(BLUE)) {
                rollDiceAnimation(blueDice, BLUE)
            }
        }
    }

    private fun updateDiceForCurrentPlayer() {
        for (player in 0..3) {
            val dice = diceForPlayer(player)

            val shouldShow =
                player in activePlayers &&
                        player == currentPlayer &&
                        !isGameOver

            dice.visibility = if (shouldShow) {
                View.VISIBLE
            } else {
                View.INVISIBLE
            }
            dice.isClickable = shouldShow && !isRolling
            dice.isEnabled = shouldShow && !isRolling
        }
        updateTurnArrow()
    }

    private fun rollDiceAnimation(
        diceView: ImageView,
        player: Int
    ) {
        if (!canRoll(player)) return

        playDiceRollSound()

        isRolling = true
        capturedThisTurn = false

        updateDiceForCurrentPlayer()
        diceView.animate().cancel()

        diceView.translationY = 0f
        diceView.translationZ = 0f
        diceView.scaleX = 2.2f   // img big
        diceView.scaleY = 2.2f
        diceView.rotation = 0f

        val liftHeight =
            9f * resources.displayMetrics.density

        diceView.animate()
            .translationY(-liftHeight)
            .rotation(-5f)
            .setDuration(60L)
            .setInterpolator(
                android.view.animation.DecelerateInterpolator()
            )
            .withEndAction {
                if (
                    isGameOver ||
                    isDestroyed ||
                    isFinishing ||
                    currentPlayer != player
                ) return@withEndAction

                var frameIndex = 0
                var frameCount = 0

                val totalFrames =
                    (rollingDiceFrames.size * 1.4f).toInt()

                val runnable = object : Runnable {
                    override fun run() {
                        if (
                            isGameOver ||
                            isDestroyed ||
                            isFinishing ||
                            currentPlayer != player
                        ) return

                        diceView.setImageResource(
                            rollingDiceFrames[frameIndex]
                        )

                        frameIndex =
                            (frameIndex + 1) % rollingDiceFrames.size

                        frameCount++

                        if (frameCount < totalFrames) {
                            handler.postDelayed(this, 25L)
                        } else {
                            finishDiceRoll(diceView, player)
                        }
                    }
                }
                handler.post(runnable)
            }
            .start()
    }

    private fun finishDiceRoll(
        diceView: ImageView,
        player: Int
    ) {
        if (
            isGameOver ||
            isDestroyed ||
            isFinishing ||
            player != currentPlayer
        ) {
            isRolling = false
            updateDiceForCurrentPlayer()
            return
        }

        lastDiceValue = DiceManager.rollDice().coerceIn(1, 6)

        diceView.setImageResource(
            diceImages[lastDiceValue - 1]
        )

        diceView.animate()
            .translationY(0f)
            .translationZ(0f)
            .rotation(0f)
            .scaleX(1.1f)          // img small
            .scaleY(1.1f)
            .setDuration(60L)
            .setInterpolator(
                android.view.animation.DecelerateInterpolator()
            )
            .start()

        if (lastDiceValue == 6) {
            consecutiveSixes++
        } else {
            consecutiveSixes = 0
        }

        if (consecutiveSixes >= 3) {
            consecutiveSixes = 0
            isRolling = false

            moveToNextPlayer()
            return
        }

        handler.postDelayed({
            if (
                isGameOver ||
                isDestroyed ||
                isFinishing ||
                currentPlayer != player
            ) return@postDelayed

            movePawnForPlayer(player, lastDiceValue)

        }, 120L)
    }

    private fun movePawnForPlayer(
        player: Int,
        diceValue: Int
    ) {
        if (isGameOver || player != currentPlayer) {
            isRolling = false
            return
        }

        val oldPosition = positions[player]

        val targetPosition = oldPosition + diceValue

        // Exact finish required.
        if (targetPosition > FINISH) {
            isRolling = false
            moveToNextPlayer()

            return
        }

        animatePawnMove(
            player = player,
            targetPosition = targetPosition
        ) {
            if (isGameOver) return@animatePawnMove

            playSafeCellSoundIfLanded(
                player,
                positions[player]
            )

            // First player reaches finish = game over.
            if (positions[player] == FINISH) {
                isRolling = false
                finishedPlayer = player
                isGameOver = true

                stopTurnArrow()
                updateDiceForCurrentPlayer()
                playWinSound()
                showResultPopup()

                return@animatePawnMove
            }

            handleCapture(player) {
                if (isGameOver) return@handleCapture
                isRolling = false

                if (
                    diceValue == 6 ||
                    capturedThisTurn
                ) {
                    updateDiceForCurrentPlayer()
                } else {
                    moveToNextPlayer()
                }
            }
        }
    }

    private fun animatePawnMove(
        player: Int,
        targetPosition: Int,
        onFinished: () -> Unit
    ) {
        val pawn = pawnForPlayer(player)

        fun moveOneStep() {
            if (isGameOver) return

            if (positions[player] >= targetPosition) {
                onFinished()
                return
            }
            positions[player]++

            playPawnMoveSound()

            val target =
                trackPaths[player][positions[player]]

            pawn.animate()
                .x(target.first)
                .y(target.second)
                .setDuration(50L)
                .setInterpolator(
                    AccelerateDecelerateInterpolator()
                )
                .withEndAction {
                    if (isGameOver) return@withEndAction

                    if (positions[player] < targetPosition) {
                        handler.postDelayed(
                            { moveOneStep() },
                            10L
                        )

                    } else {
                        onFinished()
                    }
                }
                .start()
        }
        moveOneStep()
    }

    private fun globalTrackIndex(
        player: Int,
        position: Int
    ): Int {

        return (startOffsets[player] + position) % 52
    }

    private fun handleCapture(
        player: Int,
        onFinished: () -> Unit
    ) {

        val movingPosition = positions[player]

        if (movingPosition !in 0..50) {
            onFinished()
            return
        }

        val globalCell = globalTrackIndex(
            player,
            movingPosition
        )

        if (globalCell in safeCells) {
            onFinished()
            return
        }

        val capturedPlayers = activePlayers.filter { enemy ->
            if (enemy == player) return@filter false

            val enemyPosition = positions[enemy]

            enemyPosition in 0..50 &&
                    globalTrackIndex(
                        enemy,
                        enemyPosition
                    ) == globalCell
        }

        if (capturedPlayers.isEmpty()) {
            onFinished()
            return
        }
        capturedThisTurn = true

        fun captureNext(index: Int) {
            if (isGameOver) return

            if (index >= capturedPlayers.size) {
                onFinished()
                return
            }
            val enemy = capturedPlayers[index]

            animateCapturedPawnBack(enemy) {
                captureNext(index + 1)
            }
        }
        captureNext(0)
    }

    private fun animateCapturedPawnBack(
        player: Int,
        onFinished: () -> Unit
    ) {
        val pawn = pawnForPlayer(player)
        val startPosition = positions[player]
        val path = trackPaths[player]

        if (startPosition !in 0..50 || path.isEmpty()) {
            positions[player] = 0
            placePawnAtStartingCell(player)
            onFinished()
            return
        }
        playPawnCaptureSound()
        pawn.animate().cancel()

        pawn.isClickable = false
        pawn.setOnClickListener(null)

        var currentPosition = startPosition

        fun moveBackwardOneStep() {
            if (isGameOver) return

            if (currentPosition <= 0) {
                positions[player] = 0
                placePawnAtStartingCell(player)
                onFinished()
                return
            }
            currentPosition--

            val target = path[currentPosition]

            pawn.animate()
                .x(target.first)
                .y(target.second)
                .setDuration(5L)
                .setInterpolator(
                    AccelerateDecelerateInterpolator()
                )
                .withEndAction {
                    if (isGameOver) return@withEndAction

                    handler.postDelayed(
                        { moveBackwardOneStep() },
                        1L
                    )
                }
                .start()
        }

        moveBackwardOneStep()
    }

    private fun playSafeCellSoundIfLanded(
        player: Int,
        position: Int
    ) {

        if (position !in 0..50) return
        val globalCell = globalTrackIndex(
            player,
            position
        )

        if (globalCell in safeCells) {
            playSafeCellSound()
        }
    }

    private fun moveToNextPlayer() {
        if (isGameOver) return

        consecutiveSixes = 0
        lastDiceValue = 0
        capturedThisTurn = false
        isRolling = false

        val currentIndex =
            activePlayers.indexOf(currentPlayer)

        val nextIndex =
            (currentIndex + 1) % activePlayers.size

        currentPlayer = activePlayers[nextIndex]
        updateDiceForCurrentPlayer()
    }

    private fun positionTurnArrow(player: Int) {
        val dice = diceForPlayer(player)

        val parent =
            findViewById<FrameLayout>(R.id.gameOverlay)

        val density =
            resources.displayMetrics.density

        val gap = 3f * density
        parent.post {
            if (
                isFinishing ||
                isDestroyed ||
                isRolling ||
                dice.width == 0 ||
                dice.height == 0 ||
                turnArrow.width == 0 ||
                turnArrow.height == 0
            ) return@post

            val diceLocation = IntArray(2)
            val parentLocation = IntArray(2)

            dice.getLocationOnScreen(diceLocation)
            parent.getLocationOnScreen(parentLocation)

            val diceLeft =
                diceLocation[0] - parentLocation[0]

            val diceTop =
                diceLocation[1] - parentLocation[1]

            val arrowWidth = turnArrow.width.toFloat()
            val arrowHeight = turnArrow.height.toFloat()

            turnArrow.x = (
                    diceLeft +
                            dice.width / 2f -
                            arrowWidth / 2f
                    ).coerceIn(
                    0f,
                    (parent.width - arrowWidth).coerceAtLeast(0f)
                )

            turnArrow.y = when (player) {
                RED, GREEN ->
                    diceTop - arrowHeight - gap

                YELLOW, BLUE ->
                    diceTop + dice.height + gap

                else ->
                    diceTop - arrowHeight - gap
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

    private fun updateTurnArrow() {
        if (
            isRolling ||
            isGameOver ||
            currentPlayer !in activePlayers
        ) {
            stopTurnArrow()
            return
        }
        positionTurnArrow(currentPlayer)

        turnArrow.visibility = View.VISIBLE
        turnArrow.bringToFront()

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

            interpolator =
                AccelerateDecelerateInterpolator()
            start()
        }
    }

    private fun stopTurnArrow() {
        turnArrowAnimator?.cancel()
        turnArrowAnimator = null
        turnArrow.animate().cancel()
        turnArrow.alpha = 1f
        turnArrow.visibility = View.GONE
    }

    private fun displayNameForPlayer(player: Int): String {

        val activeIndex =
            activePlayers.indexOf(player)

        val suppliedName =
            playerNames.getOrNull(activeIndex)?.trim()

        if (!suppliedName.isNullOrEmpty()) {
            return suppliedName
        }

        return when (player) {
            RED -> "Player 1"
            GREEN -> "Player 2"
            YELLOW ->
                if (playerCount == 2) "Player 2" else "Player 3"
            BLUE -> "Player 4"
            else -> "Player"
        }
    }

    private fun showResultPopup() {
        if (resultPopupShown || finishedPlayer !in activePlayers) {
            return
        }
        resultPopupShown = true
        isGameOver = true
        isRolling = false

        // Referral: Rush game successfully completed
        ReferralGameCompletion.recordEligibleGameCompleted(
            context = this,
            mode = "rush"
        )

        saveRushGameStats()
        val earnedXp = PlayerProgressManager.xpForRank(
            if (finishedPlayer == RED) 1 else 2
        )

        PlayerProgressManager.addXp(
            applicationContext,
            earnedXp
        )
        GameStreakManager.onGameCompleted(this)

        stopTurnArrow()
        playResultSound()

        val root = layoutInflater.inflate(
            R.layout.dialog_game_result,
            null,
            false
        )

        val popup =
            root.findViewById<View>(R.id.resultPopup)

        popup.layoutParams =
            popup.layoutParams.apply {
                height = ViewGroup.LayoutParams.WRAP_CONTENT
            }

        val decor =
            window.decorView as ViewGroup

        decor.addView(
            root,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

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

        val winnerTitle =
            root.findViewById<TextView>(R.id.txtWinnerTeam)

        val loserTitle =
            root.findViewById<TextView>(R.id.txtLoserTeam)

        winnerTitle.text =
            "${displayNameForPlayer(finishedPlayer)} — WINNER"

        loserTitle.visibility = View.GONE

        rowIds.forEach { rowId ->
            root.findViewById<View>(rowId).visibility =
                View.GONE
        }

        // Winner first, then remaining players.
        val ranking =
            listOf(finishedPlayer) +
                    activePlayers.filter {
                        it != finishedPlayer
                    }

        ranking.forEachIndexed { index, player ->

            val row =
                root.findViewById<View>(rowIds[index])

            val icon =
                root.findViewById<ImageView>(iconIds[index])

            val name =
                root.findViewById<TextView>(nameIds[index])

            val status =
                root.findViewById<TextView>(statusIds[index])

            val crown =
                root.findViewById<ImageView>(crownIds[index])

            row.visibility = View.VISIBLE

            icon.setImageResource(
                pawnImages.getValue(player)
            )

            name.text = displayNameForPlayer(player)

            if (index == 0) {
                crown.visibility = View.VISIBLE
                crown.setImageResource(crownImages[0])
                status.text = "Winner"
                status.setTextColor(
                    Color.rgb(255, 210, 28)
                )

            } else {
                crown.visibility = View.INVISIBLE

                status.text = "Loser"
                status.setTextColor(
                    Color.rgb(255, 100, 70)
                )
            }
        }

        root.findViewById<Button>(R.id.btnMenu)
            .setOnClickListener {
                finish()
            }

        root.findViewById<Button>(R.id.btnReplay)
            .setOnClickListener {
                recreate()
            }

        popup.post {
            popup.translationY =
                popup.height.toFloat()

            popup.animate()
                .translationY(0f)
                .setDuration(400L)
                .start()
        }
    }

    private fun setupMenu() {

        menuButton.setOnClickListener {
            showGameMenu()
        }
    }

    private fun showGameMenu() {
        if (
            isFinishing ||
            isDestroyed ||
            gameMenuDialog?.isShowing == true
        ) return

        val dialog = Dialog(this)

        dialog.requestWindowFeature(
            Window.FEATURE_NO_TITLE
        )

        dialog.setContentView(
            R.layout.dialog_game_menu
        )
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)

        dialog.window?.apply {
            setBackgroundDrawable(
                ColorDrawable(Color.TRANSPARENT)
            )

            setDimAmount(0.65f)

            addFlags(
                android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND
            )
        }

        val closeButton =
            dialog.findViewById<ImageButton>(R.id.btnCloseMenu)

        val resumeButton =
            dialog.findViewById<View>(R.id.btnResumeGame)

        val soundButton =
            dialog.findViewById<View>(R.id.btnMenuSound)

        val restartButton =
            dialog.findViewById<View>(R.id.btnRestartGame)

        val homeButton =
            dialog.findViewById<View>(R.id.btnMenuHome)

        val soundIcon =
            dialog.findViewById<ImageView>(R.id.imgSoundState)

        updateSoundIcon(soundIcon)

        closeButton.setOnClickListener {
            dialog.dismiss()
        }

        resumeButton.setOnClickListener {
            dialog.dismiss()
        }

        soundButton.setOnClickListener {
            soundEnabled = !soundEnabled
            updateSoundIcon(soundIcon)
        }

        restartButton.setOnClickListener {
            showRestartDialog(dialog)
        }

        homeButton.setOnClickListener {
            showExitHomeDialog(dialog)
        }

        dialog.setOnDismissListener {
            if (gameMenuDialog === dialog) {
                gameMenuDialog = null
            }
        }

        gameMenuDialog = dialog
        dialog.show()

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.90f).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun updateSoundIcon(imageView: ImageView) {
        imageView.setImageResource(
            if (soundEnabled) {
                R.drawable.ic_sound_on
            } else {
                R.drawable.ic_soundd
            }
        )
    }

    private fun showRestartDialog(menuDialog: Dialog) {
        if (isFinishing || isDestroyed) return
        val restartDialog = Dialog(this)

        restartDialog.requestWindowFeature(
            Window.FEATURE_NO_TITLE
        )

        restartDialog.setContentView(
            R.layout.dialog_restart_game
        )

        restartDialog.setCancelable(true)
        restartDialog.setCanceledOnTouchOutside(true)

        restartDialog.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT)
        )

        val btnCancel =
            restartDialog.findViewById<View>(R.id.btnCancel)

        val btnRestart =
            restartDialog.findViewById<View>(R.id.btnSave)

        btnCancel.setOnClickListener {
            restartDialog.dismiss()
        }

        btnRestart.setOnClickListener {
            restartDialog.dismiss()
            menuDialog.dismiss()
            recreate()
        }
        restartDialog.show()

        restartDialog.window?.apply {

            setBackgroundDrawable(
                ColorDrawable(Color.TRANSPARENT)
            )
            setGravity(Gravity.CENTER)

            setLayout(
                (resources.displayMetrics.widthPixels * 0.90f).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }

    private fun showExitHomeDialog(menuDialog: Dialog) {
        if (isFinishing || isDestroyed) return
        val exitDialog = Dialog(this)
        exitDialog.requestWindowFeature(
            Window.FEATURE_NO_TITLE
        )

        exitDialog.setContentView(
            R.layout.dialog_home
        )

        exitDialog.setCancelable(true)
        exitDialog.setCanceledOnTouchOutside(true)

        exitDialog.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT)
        )

        val btnCancel =
            exitDialog.findViewById<View>(R.id.btnCancel)

        val btnYes =
            exitDialog.findViewById<View>(R.id.btnSave)

        btnCancel.setOnClickListener {
            exitDialog.dismiss()
        }

        btnYes.setOnClickListener {
            exitDialog.dismiss()
            menuDialog.dismiss()

            val intent = android.content.Intent(
                this@RushPage,
                MainActivity::class.java
            ).apply {
                flags =
                    android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
            finish()
        }
        exitDialog.show()

        exitDialog.window?.apply {
            setBackgroundDrawable(
                ColorDrawable(Color.TRANSPARENT)
            )
            setGravity(Gravity.CENTER)

            setLayout(
                (resources.displayMetrics.widthPixels * 0.90f).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }

    private fun initializeSound() {
        val audioAttributes =
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(
                    AudioAttributes.CONTENT_TYPE_SONIFICATION
                )
                .build()

        soundPool =
            SoundPool.Builder()
                .setMaxStreams(5)
                .setAudioAttributes(audioAttributes)
                .build()

        diceRollSoundId =
            soundPool.load(this, R.raw.dice_roll, 1)

        pawnMoveSoundId =
            soundPool.load(this, R.raw.pawn_move, 1)

        winSoundId =
            soundPool.load(this, R.raw.win_sound, 1)

        resultSoundId =
            soundPool.load(this, R.raw.result_sound, 1)

        pawnCaptureSoundId =
            soundPool.load(this, R.raw.pawn_capture, 1)

        safeCellSoundId =
            soundPool.load(this, R.raw.safe_cell, 1)

        soundPool.setOnLoadCompleteListener {
                _,
                sampleId,
                status ->

            if (status == 0) {
                loadedSoundIds.add(sampleId)
            }
        }
    }

    private fun playGameSound(soundId: Int) {
        if (
            soundEnabled &&
            ::soundPool.isInitialized &&
            soundId != 0 &&
            loadedSoundIds.contains(soundId)
        ) {

            soundPool.play(
                soundId,
                0.8f,
                0.8f,
                1,
                0,
                1f
            )
        }
    }

    private fun playDiceRollSound() {
        playGameSound(diceRollSoundId)
    }

    private fun playPawnMoveSound() {
        playGameSound(pawnMoveSoundId)
    }

    private fun playWinSound() {
        playGameSound(winSoundId)
    }

    private fun playResultSound() {
        playGameSound(resultSoundId)
    }

    private fun playPawnCaptureSound() {
        playGameSound(pawnCaptureSoundId)
    }

    private fun playSafeCellSound() {
        playGameSound(safeCellSoundId)
    }

    private fun saveRushGameStats() {
        val mode = "${playerCount}p"
        val didPlayerOneWin = finishedPlayer == RED

        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            val prefs = getSharedPreferences(
                "store_progress_guest",
                MODE_PRIVATE
            )

            val gamesKey = "rush_game_stats_${mode}_gamesPlayed"
            val winsKey = "rush_game_stats_${mode}_gamesWon"

            val gamesPlayed = prefs.getInt(gamesKey, 0)
            val gamesWon = prefs.getInt(winsKey, 0)

            prefs.edit()
                .putInt(gamesKey, gamesPlayed + 1)
                .putInt(
                    winsKey,
                    gamesWon + if (didPlayerOneWin) 1 else 0
                )
                .apply()

        } else {
            val statsRef = FirebaseDatabase.getInstance()
                .getReference("users")
                .child(user.uid)
                .child("rushGameStats")
                .child(mode)

            statsRef.child("gamesPlayed")
                .setValue(ServerValue.increment(1))

            if (didPlayerOneWin) {
                statsRef.child("gamesWon")
                    .setValue(ServerValue.increment(1))
            }
        }
    }

    private fun setupTransparentStatusBar() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN

            window.statusBarColor = Color.TRANSPARENT
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val flags = window.decorView.systemUiVisibility

            window.decorView.systemUiVisibility =
                if (isDarkModeOn()) {
                    flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
                } else {
                    flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                }
        }
    }

    private fun isDarkModeOn(): Boolean {
        return (resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
    }

    override fun onDestroy() {
        gameMenuDialog?.setOnDismissListener(null)
        gameMenuDialog?.dismiss()
        gameMenuDialog = null
        stopTurnArrow()
        handler.removeCallbacksAndMessages(null)

        if (::soundPool.isInitialized) {
            soundPool.release()
            loadedSoundIds.clear()
        }
        super.onDestroy()
    }

    companion object {
        private const val RED = 0
        private const val GREEN = 1
        private const val YELLOW = 2
        private const val BLUE = 3
        private const val FINISH = 56
    }
}