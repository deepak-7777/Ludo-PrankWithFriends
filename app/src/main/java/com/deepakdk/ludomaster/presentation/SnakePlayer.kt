package com.deepakdk.ludomaster.presentation

import android.app.Dialog
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.deepakdk.ludomaster.R
import android.view.Gravity

class SnakePlayer : AppCompatActivity() {

    private lateinit var btnBack: ImageView
    private lateinit var btnComputer: TextView
    private lateinit var btnIndividual: TextView
    private lateinit var btn2P: TextView
    private lateinit var btn3P: TextView
    private lateinit var btn4P: TextView
    private lateinit var btnTheme: TextView
    private lateinit var btnPlay: TextView
    private lateinit var playerRowsContainer: View
    private lateinit var teamUpSection: View
    private lateinit var playerRow1: View
    private lateinit var playerRow2: View
    private lateinit var playerRow3: View
    private lateinit var playerRow4: View
    private var selectedBoardIndex = 0
    private lateinit var pawnPlayer1: ImageView
    private lateinit var pawnPlayer2: ImageView
    private lateinit var pawnPlayer3: ImageView
    private lateinit var pawnPlayer4: ImageView

    private var selectedPlayerCount = 2

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_snake_player)

        setupTransparentStatusBar()
        initializeViews()
        setupClickListeners()

        showIndividualContent()

        animateSelection(
            btnIndividual,
            btnIndividual,
            btnComputer
        )

        selectPlayerCount(2)
    }

    private fun initializeViews() {
        btnBack = findViewById(R.id.btnBack)
        btnComputer = findViewById(R.id.btnComputer)
        btnIndividual = findViewById(R.id.btnIndividual)

        btn2P = findViewById(R.id.btn2P)
        btn3P = findViewById(R.id.btn3P)
        btn4P = findViewById(R.id.btn4P)
        btnTheme = findViewById(R.id.btnTheme)
        btnPlay = findViewById(R.id.btnPlay)

        playerRowsContainer = findViewById(R.id.playerRowsContainer)
        teamUpSection = findViewById(R.id.computerSection)

        playerRow1 = findViewById(R.id.playerRow1)
        playerRow2 = findViewById(R.id.playerRow2)
        playerRow3 = findViewById(R.id.playerRow3)
        playerRow4 = findViewById(R.id.playerRow4)

        pawnPlayer1 = findViewById(R.id.pawnPlayer1)
        pawnPlayer2 = findViewById(R.id.pawnPlayer2)
        pawnPlayer3 = findViewById(R.id.pawnPlayer3)
        pawnPlayer4 = findViewById(R.id.pawnPlayer4)
    }

    private fun setupClickListeners() {
        btnBack.setOnClickListener {
            finish()
        }

        btnIndividual.setOnClickListener {
            showIndividualContent()
            animateSelection(
                btnIndividual,
                btnIndividual,
                btnComputer
            )
        }

        btnComputer.setOnClickListener {
            showComputerContent()
            animateSelection(
                btnComputer,
                btnIndividual,
                btnComputer
            )
        }

        btn2P.setOnClickListener {
            selectPlayerCount(2)
        }

        btn3P.setOnClickListener {
            selectPlayerCount(3)
        }

        btn4P.setOnClickListener {
            selectPlayerCount(4)
        }

        btnTheme.setOnClickListener {
            showThemeDialog()
        }

        btnPlay.setOnClickListener {
            val isComputerMode =
                teamUpSection.visibility == View.VISIBLE

            val intent = Intent(
                this,
                SnakePage::class.java
            ).apply {
                putExtra(
                    SnakePage.EXTRA_PLAYER_COUNT,
                    if (isComputerMode) 2 else selectedPlayerCount
                )

                putExtra(
                    SnakePage.EXTRA_COMPUTER_MODE,
                    isComputerMode
                )

                putExtra(
                    SnakePage.EXTRA_BOARD_INDEX,
                    selectedBoardIndex)
            }

            startActivity(intent)
        }
    }

    private fun showIndividualContent() {
        playerRowsContainer.visibility = View.VISIBLE
        teamUpSection.visibility = View.GONE

        btnIndividual.setBackgroundResource(
            R.drawable.bg_yellow_button
        )
        btnComputer.setBackgroundResource(
            R.drawable.bg_blue_button
        )
    }

    private fun showComputerContent() {
        playerRowsContainer.visibility = View.GONE
        teamUpSection.visibility = View.VISIBLE

        btnComputer.setBackgroundResource(
            R.drawable.bg_yellow_button
        )
        btnIndividual.setBackgroundResource(
            R.drawable.bg_blue_button
        )
    }

    private fun selectPlayerCount(count: Int) {
        selectedPlayerCount = count.coerceIn(2, 4)

        playerRow1.visibility = View.VISIBLE
        playerRow2.visibility = View.VISIBLE

        playerRow3.visibility =
            if (selectedPlayerCount >= 3) {
                View.VISIBLE
            } else {
                View.GONE
            }

        playerRow4.visibility =
            if (selectedPlayerCount >= 4) {
                View.VISIBLE
            } else {
                View.GONE
            }

        when (selectedPlayerCount) {
            2 -> {
                pawnPlayer1.setImageResource(R.drawable.pawn_red)
                pawnPlayer2.setImageResource(R.drawable.pawn_yellow)
            }

            3 -> {
                pawnPlayer1.setImageResource(R.drawable.pawn_red)
                pawnPlayer2.setImageResource(R.drawable.pawn_green)
                pawnPlayer3.setImageResource(R.drawable.pawn_yellow)
            }

            4 -> {
                pawnPlayer1.setImageResource(R.drawable.pawn_red)
                pawnPlayer2.setImageResource(R.drawable.pawn_green)
                pawnPlayer3.setImageResource(R.drawable.pawn_yellow)
                pawnPlayer4.setImageResource(R.drawable.pawn_blue)
            }
        }

        btn2P.setBackgroundResource(
            if (selectedPlayerCount == 2) {
                R.drawable.bg_yellow_button
            } else {
                R.drawable.bg_blue_button
            }
        )

        btn3P.setBackgroundResource(
            if (selectedPlayerCount == 3) {
                R.drawable.bg_yellow_button
            } else {
                R.drawable.bg_blue_button
            }
        )

        btn4P.setBackgroundResource(
            if (selectedPlayerCount == 4) {
                R.drawable.bg_yellow_button
            } else {
                R.drawable.bg_blue_button
            }
        )

        animateSelection(
            when (selectedPlayerCount) {
                2 -> btn2P
                3 -> btn3P
                else -> btn4P
            },
            btn2P,
            btn3P,
            btn4P
        )
    }

    private fun showThemeDialog() {
        val dialog = Dialog(this)

        val view = LayoutInflater.from(this)
            .inflate(R.layout.dialog_snake_theme, null)

        dialog.setContentView(view)
        dialog.setCancelable(true)

        val imgThemeBoard =
            view.findViewById<ImageView>(R.id.imgThemeBoard)

        val txtThemeName =
            view.findViewById<TextView>(R.id.txtThemeName)

        val txtBoardCounter =
            view.findViewById<TextView>(R.id.txtBoardCounter)

        val btnPreviousBoard =
            view.findViewById<TextView>(R.id.btnPreviousBoard)

        val btnNextBoard =
            view.findViewById<TextView>(R.id.btnNextBoard)

        val btnCloseTheme =
            view.findViewById<TextView>(R.id.btnCloseTheme)

        val boards = listOf(
            R.drawable.snake_board_1 to "Classic Board",
            R.drawable.snake_board_2 to "Board 2",
            R.drawable.snake_board_3 to "Board 3"
        )

        var currentBoardIndex = 0

        fun updateBoard() {
            imgThemeBoard.setImageResource(
                boards[currentBoardIndex].first
            )

            txtThemeName.text =
                boards[currentBoardIndex].second

            txtBoardCounter.text =
                "${currentBoardIndex + 1} / ${boards.size}"

            btnPreviousBoard.alpha =
                if (currentBoardIndex == 0) 0.45f else 1f

            btnNextBoard.alpha =
                if (currentBoardIndex == boards.lastIndex) 0.45f else 1f
        }

        btnPreviousBoard.setOnClickListener {
            if (currentBoardIndex > 0) {
                currentBoardIndex--
                updateBoard()
            }
        }

        btnNextBoard.setOnClickListener {
            if (currentBoardIndex < boards.lastIndex) {
                currentBoardIndex++
                updateBoard()
            }
        }

        imgThemeBoard.setOnClickListener {
            selectedBoardIndex = currentBoardIndex

            val selectedBoardName =
                boards[selectedBoardIndex].second

            showCustomToast("$selectedBoardName selected!")

            dialog.dismiss()
        }

        btnCloseTheme.setOnClickListener {
            dialog.dismiss()
        }

        updateBoard()

        dialog.show()

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun showCustomToast(message: String) {
        val toastView = LayoutInflater.from(this)
            .inflate(R.layout.item_toast_snake, null)

        val toastMessage =
            toastView.findViewById<TextView>(R.id.toastMessage)

        toastMessage.text = message

        val toast = android.widget.Toast(applicationContext)
        toast.duration = android.widget.Toast.LENGTH_SHORT
        toast.view = toastView
        toast.setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, 100)
        toast.show()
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
        return (
                resources.configuration.uiMode and
                        Configuration.UI_MODE_NIGHT_MASK
                ) == Configuration.UI_MODE_NIGHT_YES
    }

    private fun animateSelection(
        selectedView: View,
        vararg views: View
    ) {
        views.forEach { view ->
            view.animate().cancel()

            if (view == selectedView) {
                view.isSelected = true
                view.isActivated = true

                view.animate()
                    .translationY(-4f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(180L)
                    .start()
            } else {
                view.isSelected = false
                view.isActivated = false

                view.animate()
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(180L)
                    .start()
            }
        }
    }
}
