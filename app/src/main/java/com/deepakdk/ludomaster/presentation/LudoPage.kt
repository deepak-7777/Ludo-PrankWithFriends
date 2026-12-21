package com.deepakdk.ludomaster.presentation

import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import com.deepakdk.ludomaster.R
import com.deepakdk.ludomaster.game.DiceManager
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import android.view.animation.AccelerateDecelerateInterpolator
import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.view.Window
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.activity.OnBackPressedCallback
import com.deepakdk.ludomaster.data.GameStatsManager
import com.deepakdk.ludomaster.data.PlayerProgressManager
import com.deepakdk.ludomaster.game.GameStreakManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator

class LudoPage : AppCompatActivity() {

    private lateinit var board: ImageView
    private lateinit var redDice: ImageView
    private lateinit var greenDice: ImageView
    private lateinit var yellowDice: ImageView
    private lateinit var blueDice: ImageView
    private lateinit var menuButton: ImageButton
    private lateinit var redPawns: Array<ImageView>
    private lateinit var greenPawns: Array<ImageView>
    private lateinit var yellowPawns: Array<ImageView>
    private lateinit var bluePawns: Array<ImageView>
    private var pawnReachedFinishThisTurn = false
    private val pawnHighlightAnimators =
        mutableMapOf<ImageView, Pair<DoublePulseRingView, ValueAnimator>>()
    private val pawnBlinkAnimators =
        mutableMapOf<ImageView, AnimatorSet>()
    private val pawnOriginalBackgrounds =
        mutableMapOf<ImageView, android.graphics.drawable.Drawable?>()
    private lateinit var gameOverlay: FrameLayout
    private val redPositions = IntArray(4) { HOME }
    private val greenPositions = IntArray(4) { HOME }
    private val yellowPositions = IntArray(4) { HOME }
    private val bluePositions = IntArray(4) { HOME }
    private lateinit var kingRed: ImageView
    private lateinit var kingGreen: ImageView
    private lateinit var kingYellow: ImageView
    private lateinit var kingBlue: ImageView
    private var currentPlayer = RED
    private var isRolling = false
    private var isGameOver = false
    private var capturedThisTurn = false
    private var pawnMovedThisTurn = false
    private var consecutiveSixes = 0
    private var lastDiceValue = 0
    private var resultPopupRoot: View? = null
    private var resultPopupShown = false
    private var resultSoundEnabled = true
    private var soundEnabled = true
    private lateinit var soundPool: SoundPool
    private var diceRollSoundId: Int = 0
    private var pawnMoveSoundId: Int = 0
    private var winSoundId: Int = 0
    private var resultSoundId: Int = 0
    private var pawnCaptureSoundId: Int = 0
    private var safeCellSoundId: Int = 0
    private val loadedSoundIds = mutableSetOf<Int>()
    private var playerCount = 4
    private var isTeamUpMode = false
    private var gameMenuDialog: Dialog? = null
    private var playerNames = arrayListOf<String>()
    private val activePlayers: List<Int>
        get() = when (playerCount) {
            2 -> listOf(RED, YELLOW)
            3 -> listOf(RED, GREEN, YELLOW)
            else -> listOf(RED, GREEN, YELLOW, BLUE)
        }
    private val finishedPlayers = mutableListOf<Int>()
    private lateinit var turnArrow: ImageView
    private var turnArrowAnimator: ObjectAnimator? = null
    private val myPlayerColorName: String
        get() = intent.getStringExtra("MY_PLAYER_COLOR") ?: "RED"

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

    private val handler = Handler(Looper.getMainLooper())
    private val trackPaths = Array(4) {
        mutableListOf<Pair<Float, Float>>()
    }

    private val homePositions = arrayOf(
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
    private val startOffsets = intArrayOf(0, 13, 26, 39)
    private val safeCells = setOf(0, 8, 13, 21, 26, 34, 39, 47)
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ludo_page)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    showGameMenu()
                }
            }
        )

        isTeamUpMode = intent.getBooleanExtra("TEAM_UP_MODE", false)

        playerCount = if (isTeamUpMode) {
            4
        } else {
            intent.getIntExtra("PLAYER_COUNT", 4).coerceIn(2, 4)
        }

        isTeamUpMode = intent.getBooleanExtra("TEAM_UP_MODE", false)

        playerNames = intent
            .getStringArrayListExtra("PLAYER_NAMES")
            ?: arrayListOf()

        bindViews()
        setupTransparentStatusBar()
        setupDiceClicks()
        applySelectedBoard()
        initializeDiceSound()

        board.post {
            createAllPaths()
            placeAllPawnsInHome()
            applyPlayerCountVisibility()
            positionPlayerPanels()
            setupInitialTurn()
        }

        menuButton.setOnClickListener {
            showGameMenu()
        }
    }

    private fun teamForPlayer(player: Int): Int {
        return when (player) {
            RED, YELLOW -> 0
            GREEN, BLUE -> 1
            else -> -1
        }
    }

    private fun teammatesOf(player: Int): List<Int> {
        return when (player) {
            RED -> listOf(RED, YELLOW)
            YELLOW -> listOf(RED, YELLOW)
            GREEN -> listOf(GREEN, BLUE)
            BLUE -> listOf(GREEN, BLUE)
            else -> emptyList()
        }
    }

    private fun isTeamComplete(team: Int): Boolean {
        val teammates = when (team) {
            0 -> listOf(RED, YELLOW)
            1 -> listOf(GREEN, BLUE)
            else -> return false
        }

        return teammates.all { player ->
            positionsForPlayer(player).all { it == FINISH }
        }
    }

    private fun winningTeam(): Int? {
        return when {
            isTeamComplete(0) -> 0
            isTeamComplete(1) -> 1
            else -> null
        }
    }

    private fun showGameMenu() {
        if (isFinishing || isDestroyed || gameMenuDialog?.isShowing == true) {
            return
        }

        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_game_menu)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)

        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.65f)
            addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }

        val closeButton = dialog.findViewById<ImageButton>(R.id.btnCloseMenu)
        val resumeButton = dialog.findViewById<View>(R.id.btnResumeGame)
        val soundButton = dialog.findViewById<View>(R.id.btnMenuSound)
        val restartButton = dialog.findViewById<View>(R.id.btnRestartGame)
        val homeButton = dialog.findViewById<View>(R.id.btnMenuHome)

        closeButton.setOnClickListener {
            dialog.dismiss()
        }

        resumeButton.setOnClickListener {
            dialog.dismiss()
        }

        val soundIcon = dialog.findViewById<ImageView>(R.id.imgSoundState)

        updateSoundIcon(soundIcon)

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

    private fun showExitHomeDialog(menuDialog: Dialog) {
        if (isFinishing || isDestroyed) return

        val exitDialog = Dialog(this)
        exitDialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        exitDialog.setContentView(R.layout.dialog_home)
        exitDialog.setCancelable(true)
        exitDialog.setCanceledOnTouchOutside(true)

        exitDialog.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT)
        )

        val btnCancel = exitDialog.findViewById<View>(R.id.btnCancel)
        val btnYes = exitDialog.findViewById<View>(R.id.btnSave)

        btnCancel.setOnClickListener {
            exitDialog.dismiss()
        }

        btnYes.setOnClickListener {
            exitDialog.dismiss()
            menuDialog.dismiss()

            val intent = Intent(
                this@LudoPage,
                MainActivity::class.java
            ).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
            }

            startActivity(intent)
            finish()
        }

        exitDialog.show()

        exitDialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(android.view.Gravity.CENTER)

            val screenWidth = resources.displayMetrics.widthPixels
            setLayout(
                (screenWidth * 0.90f).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            attributes = attributes.apply {
                x = 0
                y = 0
            }
        }
    }

    private fun showRestartDialog(menuDialog: Dialog) {
        if (isFinishing || isDestroyed) return

        val restartDialog = Dialog(this)
        restartDialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        restartDialog.setContentView(R.layout.dialog_restart_game)
        restartDialog.setCancelable(true)
        restartDialog.setCanceledOnTouchOutside(true)

        restartDialog.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT)
        )

        val btnCancel = restartDialog.findViewById<View>(R.id.btnCancel)
        val btnRestart = restartDialog.findViewById<View>(R.id.btnSave)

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
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(android.view.Gravity.CENTER)

            val screenWidth = resources.displayMetrics.widthPixels
            setLayout(
                (screenWidth * 0.90f).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            attributes = attributes.apply {
                x = 0
                y = 0
            }
        }
    }

    private fun applySelectedBoard() {
        val boardResId = intent.getIntExtra(
            EXTRA_BOARD_RES_ID,
            R.drawable.board_players
        )

        board.setImageResource(boardResId)
    }

    private fun applyPlayerCountVisibility() {
        val allPawns = mapOf(
            RED to redPawns,
            GREEN to greenPawns,
            YELLOW to yellowPawns,
            BLUE to bluePawns
        )

        val allKings = mapOf(
            RED to kingRed,
            GREEN to kingGreen,
            YELLOW to kingYellow,
            BLUE to kingBlue
        )

        val allDice = mapOf(
            RED to redDice,
            GREEN to greenDice,
            YELLOW to yellowDice,
            BLUE to blueDice
        )

        val allPanels = mapOf(
            RED to findViewById<View>(R.id.redPanel),
            GREEN to findViewById<View>(R.id.greenPanel),
            YELLOW to findViewById<View>(R.id.yellowPanel),
            BLUE to findViewById<View>(R.id.bluePanel)
        )

        allPawns.forEach { (player, pawns) ->
            val active = player in activePlayers

            pawns.forEach { pawn ->
                pawn.visibility = if (active) {
                    View.VISIBLE
                } else {
                    View.GONE
                }

                pawn.isEnabled = active
                pawn.isClickable = false
                pawn.setOnClickListener(null)
            }
        }

        allKings.forEach { (player, king) ->
            king.visibility = if (player in activePlayers) {
                View.INVISIBLE
            } else {
                View.GONE
            }
        }

        allDice.forEach { (player, dice) ->
            dice.visibility = View.INVISIBLE
            dice.isClickable = false
            dice.isEnabled = false
        }

        allPanels.forEach { (player, panel) ->
            panel.visibility = if (player in activePlayers) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }
    }


    private fun bringCurrentPlayerPawnsToFront(player: Int) {
        val positions = positionsForPlayer(player)
        val pawns = pawnsForPlayer(player)

        positions.indices.forEach { index ->
            val position = positions[index]

            if (position in 0..FINISH) {
                pawns[index].bringToFront()
            }
        }
    }

    private fun startPawnHighlight(player: Int, pawnIndexes: List<Int>) {
        stopPawnHighlights()

        pawnIndexes.forEach { index ->

            val pawn = pawnsForPlayer(player)[index]

            val ringWidth = (pawn.width * 0.80f).toInt()
            val ringHeight = (pawn.width * 0.35f).toInt()

            val ringColor = when (player) {
                RED -> Color.rgb(255, 65, 65)
                GREEN -> Color.rgb(76, 220, 100)
                YELLOW -> Color.rgb(255, 210, 40)
                BLUE -> Color.rgb(50, 160, 255)
                else -> Color.WHITE
            }
            val ring = DoublePulseRingView(this, ringColor)

            gameOverlay.addView(
                ring,
                FrameLayout.LayoutParams(ringWidth, ringHeight)
            )

            ring.x = pawn.x + (pawn.width - ringWidth) / 2f
            ring.y = pawn.y + pawn.height - ringHeight * 0.90f

            pawn.bringToFront()

            val ringAnimator = ValueAnimator.ofFloat(0f, 1f).apply {

                duration = 1100L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()

                addUpdateListener {
                    ring.progress = it.animatedValue as Float
                    ring.invalidate()
                }

                start()
            }

            pawnHighlightAnimators[pawn] = ring to ringAnimator

            val blinkAnimator = ObjectAnimator.ofFloat(
                pawn,
                View.ALPHA,
                1f,
                0.35f,
                1f
            )

            val scaleXAnimator = ObjectAnimator.ofFloat(
                pawn,
                View.SCALE_X,
                1f,
                1.12f,
                1f
            )

            val scaleYAnimator = ObjectAnimator.ofFloat(
                pawn,
                View.SCALE_Y,
                1f,
                1.12f,
                1f
            )

            listOf(
                blinkAnimator,
                scaleXAnimator,
                scaleYAnimator
            ).forEach { animator ->

                animator.duration = 650L
                animator.repeatCount = ValueAnimator.INFINITE
                animator.interpolator = AccelerateDecelerateInterpolator()
            }

            AnimatorSet().apply {

                playTogether(
                    blinkAnimator,
                    scaleXAnimator,
                    scaleYAnimator
                )

                start()

                pawnBlinkAnimators[pawn] = this
            }
        }
    }

    private fun stopPawnHighlights() {

        pawnHighlightAnimators.forEach { (pawn, effect) ->

            val (ring, animator) = effect

            animator.cancel()
            gameOverlay.removeView(ring)

            pawn.alpha = 1f
            pawn.scaleX = 1f
            pawn.scaleY = 1f
        }

        pawnHighlightAnimators.clear()

        pawnBlinkAnimators.forEach { (pawn, animator) ->

            animator.cancel()

            pawn.alpha = 1f
            pawn.scaleX = 1f
            pawn.scaleY = 1f
        }

        pawnBlinkAnimators.clear()
    }

    private inner class DoublePulseRingView(
        context: android.content.Context,
        ringColor: Int
    ) : View(context) {

        var progress = 0f

        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = ringColor
        }

        private val ringRect = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            val centerX = width / 2f
            val centerY = height / 2f

            val baseWidth = width * 0.42f
            val baseHeight = height * 0.32f

            val scale = 0.85f + (0.20f * progress)

            val radiusX = baseWidth * scale
            val radiusY = baseHeight * scale

            val dotRadius = 1.7f * resources.displayMetrics.density

            ringPaint.alpha = (255f - progress * 80f).toInt()

            val dotCount = 24

            for (i in 0 until dotCount) {
                val angle = Math.PI * 2 * i / dotCount

                val x = centerX + radiusX * kotlin.math.cos(angle).toFloat()
                val y = centerY + radiusY * kotlin.math.sin(angle).toFloat()

                canvas.drawCircle(x, y, dotRadius, ringPaint)
            }
        }
    }

    private fun bindViews() {
        board = findViewById(R.id.ludoBoard)
        board = findViewById(R.id.ludoBoard)
        gameOverlay = findViewById(R.id.gameOverlay)
        redDice = findViewById(R.id.redDice)
        greenDice = findViewById(R.id.greenDice)
        yellowDice = findViewById(R.id.yellowDice)
        blueDice = findViewById(R.id.blueDice)
        menuButton = findViewById(R.id.menuButton)
        kingRed = findViewById(R.id.kingRed)
        kingGreen = findViewById(R.id.kingGreen)
        kingYellow = findViewById(R.id.kingYellow)
        kingBlue = findViewById(R.id.kingBlue)
        turnArrow = findViewById(R.id.turnArrow)

        redPawns = arrayOf(
            findViewById(R.id.redPawn1),
            findViewById(R.id.redPawn2),
            findViewById(R.id.redPawn3),
            findViewById(R.id.redPawn4)
        )

        greenPawns = arrayOf(
            findViewById(R.id.greenPawn1),
            findViewById(R.id.greenPawn2),
            findViewById(R.id.greenPawn3),
            findViewById(R.id.greenPawn4)
        )

        yellowPawns = arrayOf(
            findViewById(R.id.yellowPawn1),
            findViewById(R.id.yellowPawn2),
            findViewById(R.id.yellowPawn3),
            findViewById(R.id.yellowPawn4)
        )

        bluePawns = arrayOf(
            findViewById(R.id.bluePawn1),
            findViewById(R.id.bluePawn2),
            findViewById(R.id.bluePawn3),
            findViewById(R.id.bluePawn4)
        )
    }

    private fun setupDiceClicks() {
        redDice.setOnClickListener {
            if (canRoll(RED)) rollDiceAnimation(redDice, RED)
        }

        greenDice.setOnClickListener {
            if (canRoll(GREEN)) rollDiceAnimation(greenDice, GREEN)
        }

        yellowDice.setOnClickListener {
            if (canRoll(YELLOW)) rollDiceAnimation(yellowDice, YELLOW)
        }

        blueDice.setOnClickListener {
            if (canRoll(BLUE)) rollDiceAnimation(blueDice, BLUE)
        }
    }

    private fun canRoll(player: Int): Boolean {
        if (isGameOver || isRolling || player !in activePlayers) {
            return false
        }

        if (player != currentPlayer) return false

        if (player !in finishedPlayers) return true

        if (!isTeamUpMode) return false

        return teammatesOf(player).any { teammate ->
            teammate != player && teammate !in finishedPlayers
        }
    }

    private fun setupInitialTurn() {
        currentPlayer = RED
        updateDiceForCurrentPlayer()
    }

//    private fun diceForPlayer(player: Int): ImageView {
//        return when (player) {
//            RED -> redDice
//            GREEN -> greenDice
//            YELLOW -> yellowDice
//            else -> blueDice
//        }
//    }

    private fun pawnsForPlayer(player: Int): Array<ImageView> {
        return when (player) {
            RED -> redPawns
            GREEN -> greenPawns
            YELLOW -> yellowPawns
            else -> bluePawns
        }
    }

    private fun positionsForPlayer(player: Int): IntArray {
        return when (player) {
            RED -> redPositions
            GREEN -> greenPositions
            YELLOW -> yellowPositions
            else -> bluePositions
        }
    }

    private fun updateDiceForCurrentPlayer() {
        val diceViews = arrayOf(
            redDice,
            greenDice,
            yellowDice,
            blueDice
        )

        diceViews.forEachIndexed { player, dice ->
            val teammateCanMove = isTeamUpMode &&
                    player in finishedPlayers &&
                    teammatesOf(player).any { teammate ->
                        teammate != player &&
                                teammate !in finishedPlayers
                    }

            val active = player in activePlayers &&
                    player == currentPlayer &&
                    player !in finishedPlayers ||
                    player == currentPlayer && teammateCanMove

            val shouldShow = active && !isGameOver

            dice.visibility = if (shouldShow) {
                View.VISIBLE
            } else {
                View.INVISIBLE
            }

            dice.isClickable = shouldShow && !isRolling
            dice.isEnabled = shouldShow && !isRolling
        }

        bringCurrentPlayerPawnsToFront(currentPlayer)
        updateTurnArrow()
    }

    private fun positionPlayerPanels() {
        val redPanel = findViewById<View>(R.id.redPanel)
        val greenPanel = findViewById<View>(R.id.greenPanel)
        val bluePanel = findViewById<View>(R.id.bluePanel)
        val yellowPanel = findViewById<View>(R.id.yellowPanel)

        val density = resources.displayMetrics.density
        val gap = 6f * density
        val sideMargin = 8f * density

        val screenWidth = (findViewById<View>(android.R.id.content)).width.toFloat()
        val screenHeight = (findViewById<View>(android.R.id.content)).height.toFloat()

        val boardLeft = board.x
        val boardTop = board.y
        val boardRight = boardLeft + board.width
        val boardBottom = boardTop + board.height

        fun placePanel(panel: View, x: Float, y: Float) {
            val maxX = (screenWidth - panel.width - sideMargin).coerceAtLeast(sideMargin)
            val maxY = (screenHeight - panel.height - sideMargin).coerceAtLeast(sideMargin)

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

    private fun canPlayerTakeTurn(player: Int): Boolean {
        if (player !in activePlayers) return false

        if (player !in finishedPlayers) return true

        if (!isTeamUpMode) return false

        return teammatesOf(player).any { teammate ->
            teammate != player && teammate !in finishedPlayers
        }
    }

    private fun moveToNextPlayer() {
        if (isGameOver || activePlayers.isEmpty()) return

        stopPawnHighlights()
        clearPawnSelection()

        if (activePlayers.none { canPlayerTakeTurn(it) }) {
            isGameOver = true
            isRolling = false
            showResultPopup()
            return
        }

        val currentIndex = activePlayers.indexOf(currentPlayer)

        for (offset in 1..activePlayers.size) {
            val candidate = activePlayers[
                (currentIndex + offset).mod(activePlayers.size)
            ]

            if (canPlayerTakeTurn(candidate)) {
                currentPlayer = candidate
                break
            }
        }

        consecutiveSixes = 0
        lastDiceValue = 0
        capturedThisTurn = false
        pawnMovedThisTurn = false
        pawnReachedFinishThisTurn = false
        isRolling = false

        updateDiceForCurrentPlayer()
    }


    private fun createAllPaths() {
        if (basePath.size != 52) return

        for (player in 0..3) {
            trackPaths[player].clear()

            val outerRoute = List(51) { index ->
                basePath[(startOffsets[player] + index) % basePath.size]
            }

            val fullRoute = outerRoute + homeLanes[player]
            trackPaths[player].addAll(convertPath(fullRoute))
        }
    }

    private fun convertPath(
        coordinates: List<Pair<Int, Int>>
    ): List<Pair<Float, Float>> {
        val result = mutableListOf<Pair<Float, Float>>()
        val cell = board.width / 15f

        coordinates.forEach { coordinate ->
            val x = board.x +
                    coordinate.first * cell +
                    cell / 2f -
                    redPawns[0].width / 2f

            val y = board.y +
                    coordinate.second * cell +
                    cell / 2f -
                    redPawns[0].height / 2f

            result.add(x to y)
        }

        return result
    }

    private fun placeAllPawnsInHome() {
        for (player in 0..3) {
            val pawns = pawnsForPlayer(player)

            for (index in pawns.indices) {
                placePawnInHome(
                    pawns[index],
                    homePositions[player][index].first,
                    homePositions[player][index].second
                )
            }
        }
    }

    private fun placePawnInHome(
        pawn: ImageView,
        xRatio: Float,
        yRatio: Float
    ) {
        pawn.animate().cancel()

        pawn.x = board.x +
                board.width * xRatio -
                pawn.width / 2f

        pawn.y = board.y +
                board.height * yRatio -
                pawn.height / 2f

        pawn.rotation = 0f
        pawn.isClickable = false
        pawn.isEnabled = true
        pawn.setOnClickListener(null)
    }

    private fun rollDiceAnimation(
        diceView: ImageView,
        player: Int
    ) {
        if (!canRoll(player)) return

        playDiceRollSound()

        isRolling = true
        capturedThisTurn = false
        pawnMovedThisTurn = false
        pawnReachedFinishThisTurn = false

        updateDiceForCurrentPlayer()

        diceView.animate().cancel()

        diceView.translationY = 0f
        diceView.translationZ = 0f
        diceView.scaleX = 2.2f         // img big
        diceView.scaleY = 2.2f
        diceView.rotation = 0f

        // Small upward lift
        val liftHeight = 9f * resources.displayMetrics.density

        diceView.animate()
            .translationY(-liftHeight)
            .rotation(-5f)
            .setDuration(80L)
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

                val totalFrames = (rollingDiceFrames.size * 1.4f).toInt()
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
                            handler.postDelayed(this, 35L)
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
            player !in activePlayers ||
            player != currentPlayer ||
            !canPlayerTakeTurn(player)
        ) {
            isRolling = false
            updateDiceForCurrentPlayer()
            return
        }
        lastDiceValue = DiceManager.rollDice().coerceIn(1, 6)
        updateDiceImage(diceView, lastDiceValue)

        diceView.scaleX = 1.1f       // img small
        diceView.scaleY = 1.1f

        diceView.animate()
            .translationY(0f)
            .translationZ(0f)
            .rotation(0f)
            .setDuration(80L)
            .setInterpolator(
                android.view.animation.DecelerateInterpolator()
            )
            .start()

        handler.postDelayed({

            if (
                isGameOver ||
                isDestroyed ||
                isFinishing ||
                currentPlayer != player
            ) return@postDelayed

            if (lastDiceValue == 6) {
                consecutiveSixes++
            } else {
                consecutiveSixes = 0
            }

            if (consecutiveSixes >= 3) {
                consecutiveSixes = 0
                isRolling = false
                moveToNextPlayer()
                return@postDelayed
            }

            capturedThisTurn = false

            val movingPlayer = if (
                isTeamUpMode && player in finishedPlayers
            ) {
                teammatesOf(player).first {
                    it != player && it !in finishedPlayers
                }
            } else {
                player
            }

            movePawnForPlayer(movingPlayer, lastDiceValue) {

                if (isGameOver) return@movePawnForPlayer

                isRolling = false

                if (hasPlayerWon(movingPlayer)) {
                    finishGame(movingPlayer)
                    return@movePawnForPlayer
                }

                if (
                    (lastDiceValue == 6 && pawnMovedThisTurn) ||
                    capturedThisTurn ||
                    pawnReachedFinishThisTurn
                ) {
                    updateDiceForCurrentPlayer()
                } else {
                    consecutiveSixes = 0
                    moveToNextPlayer()
                }
            }

        }, 150L)
    }

    private fun updateDiceImage(
        diceView: ImageView,
        value: Int
    ) {
        diceView.setImageResource(diceImages[value - 1])
    }

    private fun movePawnForPlayer(
        player: Int,
        diceValue: Int,
        onFinished: () -> Unit
    ) {
        val validTurnPlayer = player == currentPlayer ||
                (isTeamUpMode &&
                        player in activePlayers &&
                        currentPlayer in finishedPlayers &&
                        teamForPlayer(player) == teamForPlayer(currentPlayer) &&
                        player !in finishedPlayers)

        if (
            isGameOver ||
            player !in activePlayers ||
            !validTurnPlayer ||
            player in finishedPlayers
        ) {
            isRolling = false
            updateDiceForCurrentPlayer()
            return
        }

        val positions = positionsForPlayer(player)
        val pawns = pawnsForPlayer(player)

        val eligiblePawns = positions.indices.filter { index ->
            val position = positions[index]

            when {
                position == HOME -> diceValue == 6
                position in 0..FINISH -> position + diceValue <= FINISH
                else -> false
            }
        }

        clearPawnSelection()
        stopPawnHighlights()

        fun moveSelectedPawn(index: Int) {
            if (isGameOver || !isRolling) return

            stopPawnHighlights()
            clearPawnSelection()

            val oldPosition = positions[index]
            pawnMovedThisTurn = true

            // HOME pawn ko bahar nikalna
            if (oldPosition == HOME) {
                positions[index] = 0
                playPawnMoveSound()

                val target = trackPaths[player][0]

                pawns[index].animate()
                    .x(target.first)
                    .y(target.second)
                    .setDuration(150L)
                    .withEndAction {
                        if (isGameOver) return@withEndAction

                        handleCapture(player, index) {
                            if (!isGameOver) {
                                onFinished()
                            }
                        }
                    }
                    .start()

                return
            }

            val targetPosition = oldPosition + diceValue

            if (targetPosition > FINISH) {
                onFinished()
                return
            }

            animatePawnMove(
                player = player,
                pawnIndex = index,
                targetPosition = targetPosition
            ) {
                if (isGameOver) return@animatePawnMove

                playSafeCellSoundIfLanded(
                    player,
                    positions[index]
                )

                if (positions[index] == FINISH) {
                    pawnReachedFinishThisTurn = true

                    val playerCompletesAllPawns = hasPlayerWon(player)

                    val willGameEnd = if (isTeamUpMode) {
                        teammatesOf(player).any { teammate ->
                            teammate != player && teammate in finishedPlayers
                        }
                    } else {
                        finishedPlayers.size + 1 >= playerCount - 1
                    }

                    if (!playerCompletesAllPawns || !willGameEnd) {
                        playWinSound()
                    }
                }

                handleCapture(player, index) {
                    if (!isGameOver) {
                        onFinished()
                    }
                }
            }
        }

        val homePawnIndex = positions.indexOfFirst { it == HOME }
        val finishedPawnCount = positions.count { it == FINISH }

        val allPawnsAtHome = positions.all { it == HOME }

        val remainingPawnsOnlyHomeOrFinished =
            finishedPawnCount > 0 &&
                    positions.all { it == HOME || it == FINISH }

        val shouldAutomaticallyBringOutHomePawn =
            diceValue == 6 &&
                    homePawnIndex != -1 &&
                    (allPawnsAtHome || remainingPawnsOnlyHomeOrFinished)

        if (shouldAutomaticallyBringOutHomePawn) {
            moveSelectedPawn(homePawnIndex)
            return
        }

        val boardPawnIndexes = positions.indices.filter { index ->
            positions[index] in 0 until FINISH
        }

        if (boardPawnIndexes.size == 2) {
            val firstIndex = boardPawnIndexes[0]
            val secondIndex = boardPawnIndexes[1]

            val bothPawnsAtSamePosition =
                positions[firstIndex] == positions[secondIndex]

            if (bothPawnsAtSamePosition) {
                val eligibleSamePositionPawns = eligiblePawns.filter {
                    it == firstIndex || it == secondIndex
                }
                val otherEligiblePawns = eligiblePawns.filter {
                    it != firstIndex && it != secondIndex
                }
                if (
                    eligibleSamePositionPawns.size == 2 &&
                    otherEligiblePawns.isEmpty()
                ) {
                    moveSelectedPawn(eligibleSamePositionPawns.first())
                    return
                }
            }
        }

        if (eligiblePawns.isEmpty()) {
            onFinished()
            return
        }
        startPawnHighlight(player, eligiblePawns)

        if (eligiblePawns.size == 1) {
            moveSelectedPawn(eligiblePawns.first())
            return
        }
        eligiblePawns.forEach { index ->
            pawns[index].isClickable = true
            pawns[index].isEnabled = true

            pawns[index].setOnClickListener {
                moveSelectedPawn(index)
            }
        }
    }

    private fun clearPawnSelection() {
        for (player in 0..3) {
            pawnsForPlayer(player).forEach { pawn ->
                pawn.isClickable = false
                pawn.setOnClickListener(null)
            }
        }
    }

    private fun animatePawnMove(
        player: Int,
        pawnIndex: Int,
        targetPosition: Int,
        onFinished: () -> Unit
    ) {
        val positions = positionsForPlayer(player)
        val pawn = pawnsForPlayer(player)[pawnIndex]
        val path = trackPaths[player]

        if (targetPosition !in 0..FINISH || targetPosition >= path.size) {
            onFinished()
            return
        }

        fun moveOneStep() {
            if (isGameOver) return

            if (positions[pawnIndex] >= targetPosition) {
                onFinished()
                return
            }

            positions[pawnIndex]++

            playPawnMoveSound()

            val position = path[positions[pawnIndex]]

            pawn.animate()
                .x(position.first)
                .y(position.second)
                .setDuration(95L)
                .withEndAction {
                    if (isGameOver) return@withEndAction

                    if (positions[pawnIndex] < targetPosition) {
                        handler.postDelayed({ moveOneStep() }, 15L)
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
        movingPawnIndex: Int,
        onFinished: () -> Unit
    ) {
        val positions = positionsForPlayer(player)
        val movingPosition = positions[movingPawnIndex]

        if (movingPosition !in 0..50) {
            onFinished()
            return
        }

        val globalCell = globalTrackIndex(player, movingPosition)

        if (globalCell in safeCells) {
            onFinished()
            return
        }

        data class CapturedPawn(
            val player: Int,
            val index: Int
        )

        val capturedPawns = mutableListOf<CapturedPawn>()

        if (isTeamUpMode) {
            val ownTeam = activePlayers.filter {
                teamForPlayer(it) == teamForPlayer(player)
            }

            val enemyTeam = activePlayers.filter {
                teamForPlayer(it) != teamForPlayer(player)
            }

            fun pawnsOnCell(team: List<Int>): List<CapturedPawn> {
                return team.flatMap { member ->
                    val memberPositions = positionsForPlayer(member)

                    memberPositions.indices
                        .filter { index ->
                            val position = memberPositions[index]

                            position in 0..50 &&
                                    globalTrackIndex(member, position) == globalCell
                        }
                        .map { index ->
                            CapturedPawn(member, index)
                        }
                }
            }

            val friendlyPawns = pawnsOnCell(ownTeam)
            val enemyPawns = pawnsOnCell(enemyTeam)

            when {
                enemyPawns.size == 1 -> {
                    capturedPawns.add(enemyPawns.first())
                }

                enemyPawns.size >= 2 && friendlyPawns.size >= 2 -> {
                    capturedPawns.addAll(enemyPawns)
                }
            }
        } else {
            for (enemy in activePlayers) {
                if (enemy == player) continue

                val enemyPositions = positionsForPlayer(enemy)

                val matchingEnemies = enemyPositions.indices.filter { index ->
                    val position = enemyPositions[index]

                    position in 0..50 &&
                            globalTrackIndex(enemy, position) == globalCell
                }

                if (matchingEnemies.size == 1) {
                    capturedPawns.add(
                        CapturedPawn(enemy, matchingEnemies.first())
                    )
                }
            }
        }

        if (capturedPawns.isEmpty()) {
            onFinished()
            return
        }

        capturedThisTurn = true

        fun animateNextCapture(index: Int) {
            if (isGameOver) return

            if (index >= capturedPawns.size) {
                onFinished()
                return
            }

            val captured = capturedPawns[index]

            animateCapturedPawnBack(
                player = captured.player,
                pawnIndex = captured.index
            ) {
                animateNextCapture(index + 1)
            }
        }

        animateNextCapture(0)
    }

    private fun animateCapturedPawnBack(
        player: Int,
        pawnIndex: Int,
        onFinished: () -> Unit
    ) {
        val positions = positionsForPlayer(player)
        val pawn = pawnsForPlayer(player)[pawnIndex]
        val path = trackPaths[player]

        val startPosition = positions[pawnIndex]

        if (startPosition !in 0..50 || path.isEmpty()) {
            positions[pawnIndex] = HOME

            placePawnInHome(
                pawn,
                homePositions[player][pawnIndex].first,
                homePositions[player][pawnIndex].second
            )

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

            // Start cell tak pahunchne ke baad pawn home mein jayegi.
            if (currentPosition <= 0) {
                positions[pawnIndex] = HOME

                placePawnInHome(
                    pawn,
                    homePositions[player][pawnIndex].first,
                    homePositions[player][pawnIndex].second
                )

                onFinished()
                return
            }

            currentPosition--

            val target = path[currentPosition]

            pawn.animate()
                .x(target.first)
                .y(target.second)
                .setDuration(5L)             // for reverse
                .setInterpolator(AccelerateDecelerateInterpolator())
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

    private fun hasPlayerWon(player: Int): Boolean {
        return positionsForPlayer(player).all { it == FINISH }
    }

    private fun kingViewForPlayer(player: Int): ImageView {
        return when (player) {
            RED -> kingRed
            GREEN -> kingGreen
            YELLOW -> kingYellow
            BLUE -> kingBlue
            else -> kingRed
        }
    }

    private fun positionKing(player: Int) {
        val king = kingViewForPlayer(player)
        board.post {
            if (board.width == 0 || board.height == 0) return@post
            val size = (board.width * 0.24f).toInt()
            king.layoutParams = king.layoutParams.apply {
                width = size
                height = size
            }

            king.post {
                val root = king.parent as? View ?: return@post
                val boardLocation = IntArray(2)
                val rootLocation = IntArray(2)

                board.getLocationOnScreen(boardLocation)
                root.getLocationOnScreen(rootLocation)

                // Center of this player's 4-pawn home section
                val home = homePositions[player]

                val centerX = home.map { it.first }.average().toFloat()
                val centerY = home.map { it.second }.average().toFloat()

                val targetX =
                    boardLocation[0] - rootLocation[0] +
                            board.width * centerX

                val targetY =
                    boardLocation[1] - rootLocation[1] +
                            board.height * centerY

                king.x = targetX - king.width / 2f
                king.y = targetY - king.height / 2f

                king.bringToFront()
            }
        }
    }

    private fun finishGame(player: Int) {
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
            moveToNextPlayer()
        }
    }

    private var gameStatsSaved = false

    private val statsPlayerColor: Int
        get() = intent.getIntExtra("MY_PLAYER_COLOR", -1)

    private fun saveMyGameStats(rank: Int, won: Boolean) {
        if (gameStatsSaved) return

        gameStatsSaved = true

        val mode = when {
            isTeamUpMode -> "teamUp"
            playerCount == 2 -> "2p"
            playerCount == 3 -> "3p"
            else -> "4p"
        }

        GameStatsManager.saveResult(
            context = applicationContext,
            mode = mode,
            won = won,
            rank = rank
        )

        val earnedXp = PlayerProgressManager.xpForRank(rank)

        PlayerProgressManager.addXp(
            context = applicationContext,
            earnedXp = earnedXp
        )
    }

    private fun showResultPopup() {
        if (resultPopupShown) return

        val winningTeamId = if (isTeamUpMode) winningTeam() else null
        if (isTeamUpMode && winningTeamId == null) return

        resultPopupShown = true
        // Referral: Local game successfully completed
        ReferralGameCompletion.recordEligibleGameCompleted(
            context = this,
            mode = "local"
        )

        GameStreakManager.onGameCompleted(applicationContext)
        playResultSound()
//        GameStatsManager.recordGameStreak(applicationContext)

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

            val ranking = finishedPlayers.toList() +
                    activePlayers.filter { it !in finishedPlayers }

            val finalRanking = ranking.take(playerCount)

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
            finish()
        }

        root.findViewById<Button>(R.id.btnReplay).setOnClickListener {
            recreate()
        }

        popup.post {
            popup.translationY = popup.height.toFloat()

            popup.animate()
                .translationY(0f)
                .setDuration(450L)
                .start()
        }
    }

    private fun initializeDiceSound() {

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(5)
            .setAudioAttributes(audioAttributes)
            .build()

        diceRollSoundId = soundPool.load(this, R.raw.dice_roll, 1)
        pawnMoveSoundId = soundPool.load(this, R.raw.pawn_move, 1)
        winSoundId = soundPool.load(this, R.raw.win_sound, 1)
        resultSoundId = soundPool.load(this, R.raw.result_sound, 1)
        pawnCaptureSoundId = soundPool.load(this, R.raw.pawn_capture, 1)
        safeCellSoundId = soundPool.load(this, R.raw.safe_cell, 1)

        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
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

    private fun playSafeCellSoundIfLanded(
        player: Int,
        position: Int
    ) {
        if (position !in 0..50) return

        val globalCell = globalTrackIndex(player, position)

        if (globalCell in safeCells) {
            playSafeCellSound()
        }
    }

    private fun displayNameForPlayer(player: Int): String {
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

    private fun positionTurnArrow(player: Int) {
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
            if (isFinishing || isDestroyed || isRolling) return@post
            if (dice.width == 0 || dice.height == 0) return@post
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


    private fun updateTurnArrow() {
        if (isRolling) {
            hideTurnArrow()
            return
        }

        if (
            isGameOver ||
            currentPlayer !in activePlayers ||
            currentPlayer in finishedPlayers
        ) {
            hideTurnArrow()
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
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    private fun hideTurnArrow() {
        turnArrowAnimator?.cancel()
        turnArrowAnimator = null

        turnArrow.animate().cancel()
        turnArrow.alpha = 1f
        turnArrow.visibility = View.GONE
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

        turnArrowAnimator?.cancel()
        turnArrowAnimator = null
        handler.removeCallbacksAndMessages(null)

        if (::soundPool.isInitialized) {
            soundPool.release()
            loadedSoundIds.clear()
        }

        super.onDestroy()
    }

    companion object {
        const val EXTRA_BOARD_RES_ID = "selected_board_res_id"
        private const val RED = 0
        private const val GREEN = 1
        private const val YELLOW = 2
        private const val BLUE = 3
        private const val HOME = -1
        private const val FINISH = 56
    }
}