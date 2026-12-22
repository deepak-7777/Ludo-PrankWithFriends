package com.deepakdk.ludomaster.presentation

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.deepakdk.ludomaster.R
import android.media.AudioAttributes
import android.media.SoundPool
import com.deepakdk.ludomaster.game.DiceManager
import com.deepakdk.ludomaster.game.GameStreakManager
import com.deepakdk.ludomaster.data.PlayerProgressManager
import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.animation.LinearInterpolator

class LudoCompPage : AppCompatActivity() {
    private lateinit var board: ImageView
    private lateinit var blueDice: ImageView
    private lateinit var greenDice: ImageView
    private lateinit var turnArrow: ImageView
    private lateinit var gameOverlay: FrameLayout
    private lateinit var menuButton: View
    private var computerDifficulty = "easy"
    private lateinit var greenPawns: Array<ImageView>
    private lateinit var bluePawns: Array<ImageView>
    private val greenPositions = IntArray(4) { HOME }
    private val bluePositions = IntArray(4) { HOME }
    private val handler = Handler(Looper.getMainLooper())
    private val paths = Array(4) { emptyList<Pair<Float, Float>>() }
    private val pawnHighlightAnimators =
        mutableMapOf<ImageView, Pair<View, ValueAnimator>>()
    private val pawnBlinkAnimators =
        mutableMapOf<ImageView, AnimatorSet>()
    private var pawnCaptureSoundId = 0
    private var safeCellSoundId = 0
    private var currentPlayer = BLUE
    private var diceValue = 0
    private var isRolling = false
    private var isGameOver = false
    private var consecutiveSixes = 0
    private var capturedThisTurn = false
    private var reachedFinishThisTurn = false
    private var pawnMovedThisRoll = false
    private var soundEnabled = true
    private lateinit var soundPool: SoundPool
    private var diceRollSoundId: Int = 0
    private var isDiceSoundLoaded = false
    private var resultPopupShown = false
    private var pawnMoveSoundId = 0
    private var winSoundId = 0
    private var resultSoundId = 0
    private var diceRollAnimator: AnimatorSet? = null
    private val loadedSounds = mutableSetOf<Int>()
    private var gameMenuDialog: Dialog? = null
    private var resultDialog: Dialog? = null
    private var arrowAnimator: ObjectAnimator? = null

    private val finishedPlayers = mutableListOf<Int>()

    private val difficulty: String
        get() = computerDifficulty.lowercase()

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
        1 to 6, 2 to 6, 3 to 6, 4 to 6, 5 to 6,
        6 to 5, 6 to 4, 6 to 3, 6 to 2, 6 to 1,
        6 to 0, 7 to 0, 8 to 0, 8 to 1, 8 to 2,
        8 to 3, 8 to 4, 8 to 5, 9 to 6, 10 to 6,
        11 to 6, 12 to 6, 13 to 6, 14 to 6, 14 to 7,
        14 to 8, 13 to 8, 12 to 8, 11 to 8, 10 to 8,
        9 to 8, 8 to 9, 8 to 10, 8 to 11, 8 to 12,
        8 to 13, 8 to 14, 7 to 14, 6 to 14, 6 to 13,
        6 to 12, 6 to 11, 6 to 10, 6 to 9, 5 to 8,
        4 to 8, 3 to 8, 2 to 8, 1 to 8, 0 to 8,
        0 to 7, 0 to 6
    )

    private val homeLanes = arrayOf(
        listOf(1 to 7, 2 to 7, 3 to 7, 4 to 7, 5 to 7, 6 to 7),
        listOf(7 to 1, 7 to 2, 7 to 3, 7 to 4, 7 to 5, 7 to 6),
        listOf(13 to 7, 12 to 7, 11 to 7, 10 to 7, 9 to 7, 8 to 7),
        listOf(7 to 13, 7 to 12, 7 to 11, 7 to 10, 7 to 9, 7 to 8)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ludo_comp_page)

        initializeDiceSound()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    showHomeConfirmation()
                }
            }
        )

        computerDifficulty = intent.getStringExtra("computer_difficulty") ?: "easy"

        board = findViewById(R.id.ludoBoard)
        blueDice = findViewById(R.id.blueDice)
        greenDice = findViewById(R.id.greenDice)
        turnArrow = findViewById(R.id.turnArrow)
        gameOverlay = findViewById(R.id.gameOverlay)
        menuButton = findViewById(R.id.menuButton)

        greenPawns = arrayOf(
            findViewById(R.id.greenPawn1),
            findViewById(R.id.greenPawn2),
            findViewById(R.id.greenPawn3),
            findViewById(R.id.greenPawn4)
        )

        bluePawns = arrayOf(
            findViewById(R.id.bluePawn1),
            findViewById(R.id.bluePawn2),
            findViewById(R.id.bluePawn3),
            findViewById(R.id.bluePawn4)
        )

        setupTransparentStatusBar()
        setupMenuButton()

        blueDice.setImageResource(R.drawable.dice_1)
        greenDice.setImageResource(R.drawable.dice_1)
        turnArrow.visibility = View.GONE

        board.post {
            createPaths()
            placeAllPawnsAtHome()
            bringPawnsForward()
            setupHumanDice()
            enableDiceForCurrentPlayer()
            updateTurnArrow()
            scheduleComputerTurn()
        }
    }

    private fun positions(player: Int): IntArray =
        if (player == GREEN) greenPositions else bluePositions

    private fun pawns(player: Int): Array<ImageView> =
        if (player == GREEN) greenPawns else bluePawns

    private fun createPaths() {
        val boardLocation = IntArray(2)
        val overlayLocation = IntArray(2)

        board.getLocationOnScreen(boardLocation)
        gameOverlay.getLocationOnScreen(overlayLocation)

        val left = (boardLocation[0] - overlayLocation[0]).toFloat()
        val top = (boardLocation[1] - overlayLocation[1]).toFloat()
        val cellSize = board.width / 15f
        val pawnSize = greenPawns[0].width.toFloat()

        for (player in 0..3) {
            val outerPath = List(51) { index ->
                basePath[(startOffsets[player] + index) % basePath.size]
            }

            paths[player] = (outerPath + homeLanes[player]).map { (column, row) ->
                val x = left + column * cellSize + cellSize / 2f - pawnSize / 2f
                val y = top + row * cellSize + cellSize / 2f - pawnSize / 2f
                x to y
            }
        }
    }

    private fun boardLeft(): Float {
        val boardLocation = IntArray(2)
        val overlayLocation = IntArray(2)
        board.getLocationOnScreen(boardLocation)
        gameOverlay.getLocationOnScreen(overlayLocation)
        return (boardLocation[0] - overlayLocation[0]).toFloat()
    }

    private fun boardTop(): Float {
        val boardLocation = IntArray(2)
        val overlayLocation = IntArray(2)
        board.getLocationOnScreen(boardLocation)
        gameOverlay.getLocationOnScreen(overlayLocation)
        return (boardLocation[1] - overlayLocation[1]).toFloat()
    }

    private fun placeAllPawnsAtHome() {
        listOf(GREEN, BLUE).forEach { player ->
            pawns(player).indices.forEach { index ->
                placePawnAtHome(player, index)
            }
        }
    }

    private fun placePawnAtHome(player: Int, index: Int) {
        val pawn = pawns(player)[index]
        val home = homePositions[player][index]

        pawn.animate().cancel()
        pawn.x = boardLeft() + board.width * home.first - pawn.width / 2f
        pawn.y = boardTop() + board.height * home.second - pawn.height / 2f
        pawn.rotation = 0f
        pawn.alpha = 1f
        pawn.scaleX = 1f
        pawn.scaleY = 1f
        pawn.isClickable = false
        pawn.isEnabled = true
        pawn.setOnClickListener(null)
    }

    private fun bringPawnsForward() {
        greenPawns.forEach { it.bringToFront() }
        bluePawns.forEach { it.bringToFront() }
        blueDice.bringToFront()
        greenDice.bringToFront()
        turnArrow.bringToFront()
        menuButton.bringToFront()
    }

    private fun setupMenuButton() {
        menuButton.setOnClickListener {
            if (!isGameOver) showGameMenu()
        }
    }

    private fun showGameMenu() {
        if (gameMenuDialog?.isShowing == true) return

        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(
            LayoutInflater.from(this).inflate(R.layout.dialog_game_menu, null)
        )
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setLayout(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        )
        dialog.setCancelable(false)

        dialog.findViewById<View>(R.id.btnCloseMenu).setOnClickListener {
            dialog.dismiss()
        }

        dialog.findViewById<View>(R.id.btnResumeGame).setOnClickListener {
            dialog.dismiss()
        }

        val soundIcon = dialog.findViewById<ImageView>(R.id.imgSoundState)
        updateSoundIcon(soundIcon)

        dialog.findViewById<View>(R.id.btnMenuSound).setOnClickListener {
            soundEnabled = !soundEnabled

            if (soundEnabled) {
                if (::soundPool.isInitialized) {
                    soundPool.autoResume()
                }
            } else {
                if (::soundPool.isInitialized) {
                    soundPool.autoPause()
                }
            }

            updateSoundIcon(soundIcon)
        }

        dialog.findViewById<View>(R.id.btnRestartGame).setOnClickListener {
            showRestartConfirmation()
        }

        dialog.findViewById<View>(R.id.btnMenuHome).setOnClickListener {
            showHomeConfirmation()
        }

        dialog.setOnDismissListener {
            if (gameMenuDialog === dialog) gameMenuDialog = null
        }

        gameMenuDialog = dialog
        dialog.show()

        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setLayout(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    private fun showRestartConfirmation() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_restart_game)
        dialog.setCancelable(false)

        dialog.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT)
        )

        dialog.findViewById<TextView>(R.id.dialogTitle).text =
            "Restart Game?"

        dialog.findViewById<TextView>(R.id.dialogMessage).text =
            "Are you sure you want to restart the game? Your current progress will be lost."

        dialog.findViewById<View>(R.id.btnCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialog.findViewById<View>(R.id.btnSave).setOnClickListener {
            dialog.dismiss()
            gameMenuDialog?.dismiss()
            recreate()
        }

        dialog.show()

        dialog.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT)
        )

        dialog.window?.setLayout(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    private fun showHomeConfirmation() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_home)
        dialog.setCancelable(false)

        dialog.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT)
        )

        dialog.findViewById<TextView>(R.id.dialogTitle).text =
            "Leave Game?"

        dialog.findViewById<View>(R.id.btnCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialog.findViewById<View>(R.id.btnSave).setOnClickListener {
            dialog.dismiss()
            gameMenuDialog?.dismiss()
            goToHome()
        }

        dialog.show()

        dialog.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT)
        )

        dialog.window?.setLayout(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    private fun updateSoundIcon(imageView: ImageView) {
        imageView.setImageResource(
            if (soundEnabled) R.drawable.ic_sound_on
            else R.drawable.ic_soundd
        )
    }

    private fun goToHome() {
        handler.removeCallbacksAndMessages(null)
        stopPawnHighlights()
        arrowAnimator?.cancel()
        arrowAnimator = null

        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        startActivity(intent)
        finish()
    }

    private fun setupHumanDice() {
        blueDice.setOnClickListener {
            if (currentPlayer == BLUE && canRoll()) {
                rollDiceAnimation(blueDice, BLUE)
            }
        }

        greenDice.setOnClickListener(null)
        greenDice.isClickable = false
    }

    private fun canRoll(): Boolean =
        !isGameOver && !isRolling && currentPlayer !in finishedPlayers



    private fun rollDiceAnimation(diceView: ImageView, player: Int) {
        if (!canRoll() || player != currentPlayer) return

        playDiceRollSound()
        stopPawnHighlights()
        clearPawnClicks()

        isRolling = true
        capturedThisTurn = false
        reachedFinishThisTurn = false
        pawnMovedThisRoll = false
        hideTurnArrow()

        enableDiceForCurrentPlayer()

        diceView.animate().cancel()

        diceView.translationY = 0f
        diceView.translationZ = 0f
        diceView.scaleX = 2.2f     // img big
        diceView.scaleY = 2.2f
        diceView.rotation = 0f

        // Small upward lift
        val liftHeight = 9f * resources.displayMetrics.density

        diceView.animate()
            .translationY(-liftHeight)
            .rotation(-5f)
            .setDuration(100L)
            .setInterpolator(
                android.view.animation.DecelerateInterpolator()
            )
            .withEndAction {

                if (isGameOver || isDestroyed ||
                    currentPlayer != player
                ) return@withEndAction

                var frameIndex = 0
                var frameCount = 0

                val totalFrames = (rollingDiceFrames.size * 1.4f).toInt()

                val runnable = object : Runnable {
                    override fun run() {

                        if (isGameOver || isDestroyed ||
                            isFinishing || currentPlayer != player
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
                            finishDiceRollAnimation(diceView, player)
                        }
                    }
                }

                handler.post(runnable)
            }
            .start()
    }

    private fun finishDiceRollAnimation(
        diceView: ImageView,
        player: Int
    ) {
        if (isGameOver || currentPlayer != player) return


        diceValue = DiceManager.rollDice().coerceIn(1, 6)

        diceView.setImageResource(diceImages[diceValue - 1])
        diceView.scaleX = 1.1f
        diceView.scaleY = 1.1f           // img small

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

            if (isGameOver || currentPlayer != player) {
                return@postDelayed
            }

            if (diceValue == 6) {
                consecutiveSixes++
            } else {
                consecutiveSixes = 0
            }

            if (consecutiveSixes >= 3) {
                consecutiveSixes = 0
                isRolling = false
                nextTurn()
                return@postDelayed
            }

            val validMoves = getValidMoves(player, diceValue)

            if (
                diceValue == 6 &&
                positions(player).all { it == HOME }
            ) {
                movePawn(player, 0)
                return@postDelayed
            }

            if (validMoves.isEmpty()) {
                isRolling = false
                clearPawnClicks()
                stopPawnHighlights()
                nextTurn()
                return@postDelayed
            }

            if (player == GREEN) {

                val chosenPawn = chooseComputerMove(validMoves)

                startPawnHighlight(
                    GREEN,
                    listOf(chosenPawn)
                )

                handler.postDelayed({

                    if (
                        !isGameOver &&
                        currentPlayer == GREEN &&
                        isRolling
                    ) {
                        stopPawnHighlights()
                        movePawn(GREEN, chosenPawn)
                    }

                }, 300L)

            } else {

                if (validMoves.size == 1) {

                    val onlyPawn = validMoves.first()

                    handler.postDelayed({

                        if (
                            !isGameOver &&
                            currentPlayer == BLUE &&
                            isRolling
                        ) {
                            movePawn(BLUE, onlyPawn)
                        }

                    }, 150L)

                } else {
                    showHumanPawnChoices(validMoves)
                }
            }

        }, 150L)
    }

    private fun getValidMoves(player: Int, roll: Int): List<Int> {
        val playerPositions = positions(player)

        return playerPositions.indices.filter { index ->
            val position = playerPositions[index]

            when {
                position == HOME -> roll == 6
                position in 0 until FINISH -> position + roll <= FINISH
                else -> false
            }
        }
    }

    private fun showHumanPawnChoices(validMoves: List<Int>) {
        clearPawnClicks()
        startPawnHighlight(BLUE, validMoves)

        validMoves.forEach { index ->
            val pawn = bluePawns[index]
            pawn.isClickable = true
            pawn.isEnabled = true

            pawn.setOnClickListener {
                if (isRolling && currentPlayer == BLUE && !isGameOver) {
                    movePawn(BLUE, index)
                }
            }
        }
    }

    private fun startPawnHighlight(player: Int, pawnIndexes: List<Int>) {
        stopPawnHighlights()

        pawnIndexes.forEach { index ->
            val pawn = pawns(player)[index]

            val ringWidth = (pawn.width * 1.15f).toInt()
            val ringHeight = (pawn.width * 0.45f).toInt()

            val ringColor = if (player == GREEN) {
                Color.rgb(76, 220, 100)
            } else {
                Color.rgb(50, 160, 255)
            }
            val ring = DoublePulseRingView(this, ringColor)

            gameOverlay.addView(
                ring,
                FrameLayout.LayoutParams(ringWidth, ringHeight)
            )
            ring.x = pawn.x + (pawn.width - ringWidth) / 2f
            ring.y = pawn.y + pawn.height - ringHeight * 0.72f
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
                1.18f,
                1f
            )

            val scaleYAnimator = ObjectAnimator.ofFloat(
                pawn,
                View.SCALE_Y,
                1f,
                1.18f,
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

    private fun clearPawnClicks() {
        (greenPawns + bluePawns).forEach { pawn ->
            pawn.isClickable = false
            pawn.isEnabled = true
            pawn.setOnClickListener(null)
        }
    }

    private inner class DoublePulseRingView(
        context: android.content.Context,
        ringColor: Int
    ) : View(context) {
        var progress = 0f

        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f * resources.displayMetrics.density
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

            val dotRadius = 2.2f * resources.displayMetrics.density

            ringPaint.style = Paint.Style.FILL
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

    private fun chooseComputerMove(validMoves: List<Int>): Int {
        if (validMoves.size == 1) return validMoves.first()

        return when (difficulty) {
            "easy" -> validMoves.random()
            "medium" -> validMoves.maxByOrNull { index ->
                scoreMediumMove(index)
            } ?: validMoves.random()

            "hard" -> validMoves.maxByOrNull { index ->
                scoreHardMove(index)
            } ?: validMoves.random()

            else -> validMoves.random()
        }
    }

    private fun scoreMediumMove(index: Int): Int {
        val oldPosition = greenPositions[index]

        if (oldPosition == HOME) {
            val startCell = startOffsets[GREEN]
            var score = 25

            if (hasCapturablePawn(GREEN, 0)) score += 500
            if (startCell in safeCells) score += 40

            return score
        }

        val target = oldPosition + diceValue
        var score = target * 2

        if (target == FINISH) return score + 1000

        val globalCell = (startOffsets[GREEN] + target) % 52

        if (hasCapturablePawn(GREEN, target)) {
            score += 500
        }

        if (globalCell in safeCells) {
            score += 40
        }

        if (countOpponentThreats(target, GREEN) > 0) {
            score -= 80
        }

        return score
    }

    private fun scoreHardMove(index: Int): Int {
        val oldPosition = greenPositions[index]

        if (oldPosition == HOME) {
            val startCell = startOffsets[GREEN]
            var score = 30

            if (hasCapturablePawn(GREEN, 0)) score += 900
            if (startCell in safeCells) score += 100

            val threatsAfterMove = countOpponentThreats(0, GREEN)
            score -= threatsAfterMove * 120

            return score
        }

        val target = oldPosition + diceValue
        var score = target * 3

        if (target == FINISH) {
            return score + 2000
        }

        val globalCell = (startOffsets[GREEN] + target) % 52

        if (hasCapturablePawn(GREEN, target)) {
            score += 900
        }

        if (globalCell in safeCells) {
            score += 100
        }

        val threats = countOpponentThreats(target, GREEN)
        score -= threats * 120

        if (target >= 45) {
            score += 30
        }

        return score
    }

    private fun countOpponentThreats(
        targetPosition: Int,
        player: Int
    ): Int {
        if (targetPosition !in 0..50) return 0

        val targetGlobalCell =
            (startOffsets[player] + targetPosition) % 52

        if (targetGlobalCell in safeCells) return 0

        val enemy = if (player == GREEN) BLUE else GREEN

        return positions(enemy).count { enemyPosition ->
            if (enemyPosition !in 0..50) {
                false
            } else {
                val enemyGlobalCell =
                    (startOffsets[enemy] + enemyPosition) % 52

                val distance =
                    (targetGlobalCell - enemyGlobalCell + 52) % 52

                distance in 1..6
            }
        }
    }

    private fun hasCapturablePawn(player: Int, target: Int): Boolean {
        if (target !in 0..50) return false

        val globalCell = (startOffsets[player] + target) % 52
        val enemy = if (player == GREEN) BLUE else GREEN

        val enemies = positions(enemy).count { enemyPosition ->
            enemyPosition in 0..50 &&
                    (startOffsets[enemy] + enemyPosition) % 52 == globalCell
        }

        return enemies == 1 && globalCell !in safeCells
    }

    private fun movePawn(player: Int, index: Int) {
        if (isGameOver || !isRolling || player != currentPlayer) return

        stopPawnHighlights()
        clearPawnClicks()

        val playerPositions = positions(player)
        val pawn = pawns(player)[index]
        val oldPosition = playerPositions[index]

        if (oldPosition == HOME) {
            if (diceValue != 6) return

            playerPositions[index] = 0
            pawnMovedThisRoll = true
            playPawnMoveSound()

            val target = paths[player][0]
            pawn.animate()
                .x(target.first)
                .y(target.second)
                .setDuration(180L)
                .withEndAction {
                    if (!isGameOver) {
                        handleCapture(player, index) {
                            completeMove(player)
                        }
                    }
                }
                .start()
            return
        }

        val targetPosition = oldPosition + diceValue

        if (targetPosition > FINISH) {
            completeMove(player)
            return
        }

        pawnMovedThisRoll = true

        moveStepByStep(player, index, targetPosition) {
            playSafeCellSoundIfLanded(player, playerPositions[index])
            if (playerPositions[index] == FINISH) {
                reachedFinishThisTurn = true

                if (!playerPositions.all { it == FINISH }) {
                    playWinSound()
                }
            }
            handleCapture(player, index) {
                completeMove(player)
            }
        }
    }

    private fun moveStepByStep(
        player: Int,
        index: Int,
        targetPosition: Int,
        onComplete: () -> Unit
    ) {
        val playerPositions = positions(player)
        val pawn = pawns(player)[index]

        fun step() {
            if (isGameOver || isDestroyed) return

            if (playerPositions[index] >= targetPosition) {
                onComplete()
                return
            }

            playerPositions[index]++
            playPawnMoveSound()

            val target = paths[player][playerPositions[index]]

            pawn.animate()
                .x(target.first)
                .y(target.second)
                .setDuration(95L)
                .withEndAction {
                    if (playerPositions[index] < targetPosition) {
                        handler.postDelayed({ step() }, 15L)
                    } else {
                        onComplete()
                    }
                }
                .start()
        }

        step()
    }

    private fun handleCapture(
        player: Int,
        pawnIndex: Int,
        onComplete: () -> Unit
    ) {
        val position = positions(player)[pawnIndex]

        if (position !in 0..50) {
            onComplete()
            return
        }

        val globalCell = (startOffsets[player] + position) % 52

        if (globalCell in safeCells) {
            onComplete()
            return
        }

        val enemy = if (player == GREEN) BLUE else GREEN
        val enemyPositions = positions(enemy)

        val captured = enemyPositions.indices.filter { index ->
            val enemyPosition = enemyPositions[index]

            enemyPosition in 0..50 &&
                    (startOffsets[enemy] + enemyPosition) % 52 == globalCell
        }

        if (captured.size != 1) {
            onComplete()
            return
        }

        capturedThisTurn = true
        playPawnCaptureSound()

        animateCapturedPawnBack(enemy, captured.first()) {
            if (!isGameOver) onComplete()
        }
    }

    private fun animateCapturedPawnBack(
        player: Int,
        pawnIndex: Int,
        onComplete: () -> Unit
    ) {
        val playerPositions = positions(player)
        val pawn = pawns(player)[pawnIndex]
        val startPosition = playerPositions[pawnIndex]

        if (startPosition !in 0..50) {
            playerPositions[pawnIndex] = HOME
            placePawnAtHome(player, pawnIndex)
            onComplete()
            return
        }

        pawn.animate().cancel()
        pawn.bringToFront()

        var pathPosition = startPosition

        fun moveBackward() {
            if (isDestroyed || isFinishing) return

            if (pathPosition <= 0) {
                playerPositions[pawnIndex] = HOME
                placePawnAtHome(player, pawnIndex)
                bringPawnsForward()
                onComplete()
                return
            }

            pathPosition--

            val target = paths[player][pathPosition]

            pawn.animate()
                .x(target.first)
                .y(target.second)
                .setDuration(5L)
                .withEndAction {
                    handler.postDelayed({ moveBackward() }, 1L)
                }
                .start()
        }

        moveBackward()
    }

    private fun completeMove(player: Int) {
        if (isGameOver) return

        if (positions(player).all { it == FINISH }) {
            if (player !in finishedPlayers) {
                finishedPlayers.add(player)
            }

            isRolling = false
            isGameOver = true
            // Record first eligible completed game for referral.
            ReferralGameCompletion.recordEligibleGameCompleted(
                context = this,
                mode = "computer"
            )
            GameStreakManager.onGameCompleted(applicationContext)

            stopPawnHighlights()
            clearPawnClicks()

            handler.removeCallbacksAndMessages(null)

            arrowAnimator?.cancel()
            arrowAnimator = null
            turnArrow.visibility = View.GONE

            blueDice.isEnabled = false
            greenDice.isEnabled = false

            showResultPopup(player)
            return
        }

        isRolling = false
        enableDiceForCurrentPlayer()

        val extraTurn = (diceValue == 6 && pawnMovedThisRoll) ||
                capturedThisTurn ||
                reachedFinishThisTurn

        if (extraTurn) {
            updateTurnArrow()
            scheduleComputerTurn()
        } else {
            nextTurn()
        }
    }

    private fun saveComputerGameStats(won: Boolean) {
        val prefs = getSharedPreferences(
            "store_progress_guest",
            MODE_PRIVATE
        )

        val gamesPlayed = prefs.getInt(
            "computer_game_stats_gamesPlayed", 0
        )

        val gamesWon = prefs.getInt(
            "computer_game_stats_gamesWon", 0
        )

        val gamesLost = prefs.getInt(
            "computer_game_stats_gamesLost", 0
        )

        prefs.edit().apply {
            putInt(
                "computer_game_stats_gamesPlayed",
                gamesPlayed + 1
            )

            if (won) {
                putInt(
                    "computer_game_stats_gamesWon",
                    gamesWon + 1
                )
            } else {
                putInt(
                    "computer_game_stats_gamesLost",
                    gamesLost + 1
                )
            }

            apply()
        }
        val earnedXp = PlayerProgressManager.xpForRank(
            if (won) 1 else 2
        )

        PlayerProgressManager.addXp(
            applicationContext,
            earnedXp
        )
    }

    private fun showResultPopup(winner: Int) {
        if (resultPopupShown || isFinishing || isDestroyed) return

        resultPopupShown = true
        isGameOver = true

        playResultSound()
        stopPawnHighlights()
        clearPawnClicks()

        handler.removeCallbacksAndMessages(null)
        arrowAnimator?.cancel()
        arrowAnimator = null

        turnArrow.visibility = View.GONE
        blueDice.isEnabled = false
        greenDice.isEnabled = false

        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_comp_result)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)

        val txtGameOver =
            dialog.findViewById<TextView>(R.id.txtGameOver)

        val txtPlayer1 =
            dialog.findViewById<TextView>(R.id.txtPlayer1)
        val statusPlayer1 =
            dialog.findViewById<TextView>(R.id.statusPlayer1)
        val iconPlayer1 =
            dialog.findViewById<ImageView>(R.id.iconPlayer1)

        val txtPlayer3 =
            dialog.findViewById<TextView>(R.id.txtPlayer3)
        val statusPlayer3 =
            dialog.findViewById<TextView>(R.id.statusPlayer3)
        val iconPlayer3 =
            dialog.findViewById<ImageView>(R.id.iconPlayer3)

        val btnMenu =
            dialog.findViewById<androidx.appcompat.widget.AppCompatButton>(R.id.btnMenu)
        val btnReplay =
            dialog.findViewById<androidx.appcompat.widget.AppCompatButton>(R.id.btnReplay)

        val computerWon = winner == GREEN
        saveComputerGameStats(won = !computerWon)

        txtGameOver?.text = if (computerWon) {
            "Computer Wins!"
        } else {
            "You Win!"
        }

        // Winner in Player 1 row
        txtPlayer1?.text = if (computerWon) "Computer" else "You"
        statusPlayer1?.text = "WINNER"
        iconPlayer1?.setImageResource(
            if (computerWon) R.drawable.pawn_green
            else R.drawable.pawn_blue
        )

        // Loser in Player 3 row
        txtPlayer3?.text = if (computerWon) "You" else "Computer"
        statusPlayer3?.text = "LOSER"
        iconPlayer3?.setImageResource(
            if (computerWon) R.drawable.pawn_blue
            else R.drawable.pawn_green
        )

        btnMenu?.setOnClickListener {
            dialog.dismiss()
            resultDialog = null
            goToHome()
        }

        btnReplay?.setOnClickListener {
            dialog.dismiss()
            resultDialog = null
            recreate()
        }

        resultDialog = dialog

        dialog.setOnDismissListener {
            if (resultDialog === dialog) {
                resultDialog = null
            }
        }

        dialog.show()

        dialog.show()

        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }

    private fun nextTurn() {
        if (isGameOver) return

        stopPawnHighlights()
        clearPawnClicks()

        consecutiveSixes = 0
        currentPlayer = if (currentPlayer == BLUE) GREEN else BLUE
        isRolling = false

        enableDiceForCurrentPlayer()
        updateTurnArrow()
        scheduleComputerTurn()
    }

    private fun enableDiceForCurrentPlayer() {
        val humanTurn = currentPlayer == BLUE && !isGameOver
        val computerTurn = currentPlayer == GREEN && !isGameOver

        blueDice.visibility = if (humanTurn) View.VISIBLE else View.INVISIBLE
        greenDice.visibility = if (computerTurn) View.VISIBLE else View.INVISIBLE

        blueDice.isEnabled = humanTurn && !isRolling
        blueDice.isClickable = blueDice.isEnabled

        greenDice.isEnabled = false
        greenDice.isClickable = false

        blueDice.bringToFront()
        greenDice.bringToFront()
        menuButton.bringToFront()
        turnArrow.bringToFront()
    }

    private fun initializeDiceSound() {

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(10)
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
                loadedSounds.add(sampleId)
            }
        }
    }

    private fun playSoundEffect(soundId: Int, volume: Float = 0.8f) {

        if (!soundEnabled) return
        if (!::soundPool.isInitialized) return
        if (soundId !in loadedSounds) return

        soundPool.play(
            soundId,
            volume,
            volume,
            1,
            0,
            1f
        )
    }

    private fun playDiceRollSound() {
        playSoundEffect(diceRollSoundId)
    }

    private fun playPawnMoveSound() {
        playSoundEffect(pawnMoveSoundId, 0.7f)
    }

    private fun playWinSound() {
        playSoundEffect(winSoundId)
    }

    private fun playResultSound() {
        playSoundEffect(resultSoundId)
    }

    private fun playPawnCaptureSound() {
        playSoundEffect(pawnCaptureSoundId, 0.9f)
    }

    private fun playSafeCellSound() {
        playSoundEffect(safeCellSoundId, 0.9f)
    }

    private fun playSafeCellSoundIfLanded(player: Int, position: Int) {
        if (position !in 0..50) return

        val globalCell = (startOffsets[player] + position) % 52

        if (globalCell in safeCells) {
            playSafeCellSound()
        }
    }

    private fun scheduleComputerTurn() {
        if (isGameOver || currentPlayer != GREEN) return

        enableDiceForCurrentPlayer()

        handler.postDelayed({
            if (!isGameOver && currentPlayer == GREEN && !isRolling) {
                rollDiceAnimation(greenDice, GREEN)
            }
        }, 400L)
    }

    private fun positionTurnArrow(player: Int) {
        val dice = if (player == GREEN) greenDice else blueDice
        val parent = gameOverlay
        val gap = 3f * resources.displayMetrics.density

        parent.post {
            if (isFinishing || isDestroyed || isGameOver || isRolling) return@post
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
                GREEN -> diceTop - arrowHeight - gap
                BLUE -> diceTop + dice.height + gap
                else -> diceTop - arrowHeight - gap
            }.coerceIn(
                0f,
                (parent.height - arrowHeight).coerceAtLeast(0f)
            )

            turnArrow.rotation = when (player) {
                GREEN -> 270f
                BLUE -> 90f
                else -> 0f
            }

            turnArrow.visibility = View.VISIBLE
            turnArrow.bringToFront()
        }
    }

    private fun updateTurnArrow() {
        if (isGameOver) {
            hideTurnArrow()
            return
        }

        if (currentPlayer == GREEN) {
            hideTurnArrow()
            return
        }

        if (isRolling) {
            hideTurnArrow()
            return
        }
        positionTurnArrow(BLUE)

        turnArrow.visibility = View.VISIBLE
        turnArrow.bringToFront()

        if (arrowAnimator?.isRunning == true) return

        arrowAnimator?.cancel()

        arrowAnimator = ObjectAnimator.ofFloat(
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
        arrowAnimator?.cancel()
        arrowAnimator = null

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

    @SuppressLint("MissingSuperCall", "GestureBackNavigation")
    override fun onBackPressed() {
        if (!isGameOver) {
            showGameMenu()
        } else {
            showGameMenu()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        diceRollAnimator?.cancel()
        diceRollAnimator = null
        stopPawnHighlights()

        arrowAnimator?.cancel()
        arrowAnimator = null

        gameMenuDialog?.setOnDismissListener(null)
        gameMenuDialog?.dismiss()
        gameMenuDialog = null

        resultDialog?.setOnDismissListener(null)
        resultDialog?.dismiss()
        resultDialog = null

        if (::soundPool.isInitialized) {
            soundPool.release()
        }

        super.onDestroy()
    }

    companion object {
        private const val GREEN = 1
        private const val BLUE = 3
        private const val HOME = -1
        private const val FINISH = 56
    }
}