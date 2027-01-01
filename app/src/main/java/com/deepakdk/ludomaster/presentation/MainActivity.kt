package com.deepakdk.ludomaster.presentation

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.widget.EditText
import androidx.appcompat.widget.AppCompatButton
import android.text.InputFilter
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.deepakdk.ludomaster.R
import com.deepakdk.ludomaster.game.OnlinePrankRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.deepakdk.ludomaster.MusicManager
import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->

            if (isGranted) {
                // Notification permission granted
            } else {
                // User denied notification permission
            }
        }

    private lateinit var auth: FirebaseAuth
    private val settingsPrefs by lazy {
        getSharedPreferences("game_settings", MODE_PRIVATE)
    }
    private var settingsDialog: Dialog? = null
    private val settingsHandler = Handler(Looper.getMainLooper())
    private var isSoundOn = true
    private var isMusicOn = true
    private lateinit var txtCoins: TextView
    private var gemsListener: ValueEventListener? = null
    private var gemsListenerUid: String? = null
    private var settingsInitialized = false
    private var settingsLoadListener: ValueEventListener? = null
    private var profileListener: ValueEventListener? = null
    private var profileListenerUid: String? = null
    private fun isUserSignedIn(): Boolean {
        return auth.currentUser != null
    }

    private val autoCloseSettings = Runnable {
        settingsDialog?.dismiss()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        auth = FirebaseAuth.getInstance()

        loadLocalSettings()
        loadHomeProfile()
        setupCoins()
        setupTransparentStatusBar()

        val btnRate = findViewById<ImageView>(R.id.btnRate)
        val btnShare = findViewById<ImageView>(R.id.btnShare)
        val dailyRewards = findViewById<ImageView>(R.id.dailyrewards)
        val imgThemes = findViewById<ImageView>(R.id.imgThemes)
        val btnCoins = findViewById<LinearLayout>(R.id.btnCoins)
        val imgProfile = findViewById<ImageView>(R.id.imgProfile)
        val imgSettings = findViewById<ImageView>(R.id.imgSettings)
        val btnComputer = findViewById<LinearLayout>(R.id.btnComputer)
        val btnLocal = findViewById<LinearLayout>(R.id.btnLocal)
        val btnPrank = findViewById<LinearLayout>(R.id.btnPrankGame)
        val btnSnake = findViewById<LinearLayout>(R.id.btnSnakeLadder)

        listOf(
            btnRate,
            btnLocal,
            imgThemes,
            btnCoins,
            imgProfile,
            imgSettings,
            btnComputer,
            btnPrank,
            btnSnake,
            btnShare,
            dailyRewards
        ).forEach { view ->
            addClickAnimation(view)
        }

        setupComputerButton()

        dailyRewards.setOnClickListener {
            showDailyRewardDialog()
        }

        btnLocal.setOnClickListener {
            showLocalModeDialog()
        }

        btnSnake.setOnClickListener {
            startActivity(Intent(this, SnakePlayer::class.java))
        }

        btnPrank.setOnClickListener {
            showPrankModeDialog()
        }

        btnShare.setOnClickListener {
            startActivity(Intent(this, ReferralActivity::class.java))
        }

//        btnShare.setOnClickListener {
//            val playStoreLink =
//                "https://play.google.com/store/apps/details?id=$packageName"
//
//            val shareMessage =
//                "🎲 Play Ludo App!\n" +
//                        "👥 Challenge friends and enjoy exciting game modes.\n\n" +
//                        "Download now:\n$playStoreLink"
//
//            val shareIntent = Intent(Intent.ACTION_SEND).apply {
//                type = "text/plain"
//                putExtra(Intent.EXTRA_TEXT, shareMessage)
//            }
//
//            startActivity(
//                Intent.createChooser(
//                    shareIntent,
//                    "Share Ludo App"
//                )
//            )
//        }

        btnRate.setOnClickListener {
            val feedbackIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:")

                putExtra(
                    Intent.EXTRA_EMAIL,
                    arrayOf("vmpk77@gmail.com")
                )

                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Feedback for Ludo App"
                )

                putExtra(
                    Intent.EXTRA_TEXT,
                    "Hello Ludo App Team,\n\n" +
                            "I would like to share my feedback:\n\n"
                )
            }
            try {
                startActivity(
                    Intent.createChooser(
                        feedbackIntent,
                        "Send Feedback"
                    )
                )
            } catch (e: ActivityNotFoundException) {
                showCustomToastThird("No email app found")
            }
        }

        imgProfile.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        btnCoins.setOnClickListener {
            val intent = Intent(this, StoreActivity::class.java)
            intent.putExtra("open_tab", "gems")
            startActivity(intent)
        }

        imgThemes.setOnClickListener {
            val intent = Intent(this, StoreActivity::class.java)
            intent.putExtra("open_tab", "dice")
            startActivity(intent)
        }

        imgSettings.setOnClickListener {
            showSettingsDialog()
        }
        settingsInitialized = true

        window.decorView.post {
            requestNotificationPermission()
        }

    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return
        }
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (ContextCompat.checkSelfPermission(
                this,
                permission
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val prefs = getSharedPreferences(
            "notification_permission",
            MODE_PRIVATE
        )
        val alreadyRequested = prefs.getBoolean(
            "requested",
            false
        )
        if (alreadyRequested) return

        prefs.edit()
            .putBoolean("requested", true)
            .apply()
        notificationPermissionLauncher.launch(permission)
    }

    override fun onResume() {
        super.onResume()

        if (::auth.isInitialized) {
            loadHomeProfile()
            loadTotalGems()

            if (settingsInitialized) {
                syncSettingsWithFirebase()
            }
        }
        ReferralRewardProcessor.start()
    }

    override fun onPause() {
        ReferralRewardProcessor.stop()
        super.onPause()
    }

    private fun setupCoins() {
        txtCoins = findViewById(R.id.txtCoins)
        loadTotalGems()
    }

    private fun loadTotalGems() {
        val user = auth.currentUser

        if (user == null) {
            removeGemsListener()

            val guestPrefs = getSharedPreferences(
                "store_progress_guest",
                MODE_PRIVATE
            )

            txtCoins.text = guestPrefs.getInt("gem_balance", 0).toString()
            return
        }

        if (gemsListenerUid == user.uid && gemsListener != null) {
            return
        }

        removeGemsListener()

        // Clear the old account's balance while the new one loads.
        txtCoins.text = "0"

        val gemsRef = FirebaseDatabase.getInstance()
            .getReference("users")
            .child(user.uid)
            .child("gems")

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (isFinishing || isDestroyed) return
                if (auth.currentUser?.uid != user.uid) return

                val totalGems = snapshot.getValue(Int::class.java) ?: 0
                txtCoins.text = totalGems.toString()
            }

            override fun onCancelled(error: DatabaseError) {
                if (auth.currentUser?.uid != user.uid) return
            }
        }

        gemsListener = listener
        gemsListenerUid = user.uid
        gemsRef.addValueEventListener(listener)
    }

    private fun showDailyRewardDialog() {
        val dialog = Dialog(this)

        val view = layoutInflater.inflate(
            R.layout.dialog_daily_reward,
            null
        )

        dialog.setContentView(view)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(true)

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        val btnClaim = view.findViewById<TextView>(
            R.id.btnRewardOk
        )

        val txtMessage = view.findViewById<TextView>(
            R.id.txtRewardMessage
        )

        val originalTint = btnClaim.backgroundTintList

        fun updateClaimButton(claimed: Boolean) {
            if (claimed) {
                btnClaim.text = "CLAIMED"
                btnClaim.isEnabled = false
                btnClaim.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(
                        android.graphics.Color.GRAY
                    )
                btnClaim.alpha = 0.75f
            } else {
                btnClaim.text = "CLAIM"
                btnClaim.isEnabled = true
                btnClaim.backgroundTintList = originalTint
                btnClaim.alpha = 1f
            }
        }

        // Close button
        view.findViewById<ImageButton>(
            R.id.btnCloseReward
        ).setOnClickListener {
            dialog.dismiss()
        }

        // Claim button
        btnClaim.isEnabled = false

        btnClaim.setOnClickListener {

            btnClaim.isEnabled = false

            DailyRewardManager.claim(this) { result ->

                if (isFinishing || isDestroyed || !dialog.isShowing) {
                    return@claim
                }

                when {
                    result.success -> {

                        // Update Gems counter immediately
                        result.newBalance?.let { balance ->
                            txtCoins.text = balance.toString()
                        } ?: loadTotalGems()

                        updateClaimButton(true)

                        txtMessage.text =
                            "You received 5 Gems!"
                    }

                    result.alreadyClaimed -> {

                        updateClaimButton(true)

                        txtMessage.text =
                            "You have already claimed today's reward."
                    }

                    else -> {

                        updateClaimButton(false)

                        txtMessage.text =
                            "Unable to claim. Please try again."
                    }
                }
            }
        }

        // Show dialog BEFORE checking reward status
        dialog.show()

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.88f).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        dialog.window?.setDimAmount(0.65f)

        dialog.window?.addFlags(
            WindowManager.LayoutParams.FLAG_DIM_BEHIND
        )

        // Check today's reward status
        DailyRewardManager.checkClaimStatus(this) { claimed ->

            if (!isFinishing && !isDestroyed && dialog.isShowing) {

                updateClaimButton(claimed)

                txtMessage.text = if (claimed) {
                    "You have already claimed today's reward."
                } else {
                    "Collect your daily reward of 5 Gems!"
                }
            }
        }
    }

    private fun setupComputerButton() {
        val btnComputer = findViewById<LinearLayout>(R.id.btnComputer)

        btnComputer.setOnClickListener {
            showComputerDifficultyDialog()
        }
    }

    private fun showComputerDifficultyDialog() {
        val dialog = Dialog(this)

        val view = layoutInflater.inflate(
            R.layout.dialog_select_difficulty,
            null
        )

        dialog.setContentView(view)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(true)

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        val imgEasy = view.findViewById<ImageView>(
            R.id.imgDifficultyEasy
        )

        val imgMedium = view.findViewById<ImageView>(
            R.id.imgDifficultyMedium
        )

        val imgHard = view.findViewById<ImageView>(
            R.id.imgDifficultyHard
        )

        val txtSelected = view.findViewById<TextView>(
            R.id.txtSelectedDifficulty
        )

        val btnStart = view.findViewById<TextView>(
            R.id.btnStartComputerGame
        )

        val btnClose = view.findViewById<ImageButton>(
            R.id.btnCloseDifficulty
        )

        var selectedDifficulty = "easy"



        fun updateSelectedDifficulty(difficulty: String) {
            selectedDifficulty = difficulty

            txtSelected.text = when (difficulty) {
                "easy" -> "Selected: Easy"
                "medium" -> "Selected: Medium"
                "hard" -> "Selected: Hard"
                else -> "Selected: Easy"
            }

            val selectedView = when (difficulty) {
                "easy" -> imgEasy
                "medium" -> imgMedium
                "hard" -> imgHard
                else -> imgEasy
            }

            animateDifficultySelection(
                selectedView,
                imgEasy,
                imgMedium,
                imgHard
            )
        }

        imgEasy.setOnClickListener {
            updateSelectedDifficulty("easy")
        }

        imgMedium.setOnClickListener {
            updateSelectedDifficulty("medium")
        }

        imgHard.setOnClickListener {
            updateSelectedDifficulty("hard")
        }

        btnClose.setOnClickListener {
            dialog.dismiss()
        }

        btnStart.setOnClickListener {
            val intent = Intent(this, LudoCompPage::class.java)
            intent.putExtra(
                "computer_difficulty",
                selectedDifficulty
            )

            dialog.dismiss()
            startActivity(intent)
        }

        updateSelectedDifficulty("easy")

        dialog.show()

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.94f).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun showLocalModeDialog() {

        val dialog = Dialog(this)

        val view = layoutInflater.inflate(
            R.layout.dialog_local_rush,
            null
        )

        dialog.setContentView(view)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(true)

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        val imgLocal = view.findViewById<ImageView>(R.id.imgLocal)
        val imgRush = view.findViewById<ImageView>(R.id.imgRush)

        val txtSelected = view.findViewById<TextView>(R.id.txtSelectedMode)
        val btnNext = view.findViewById<TextView>(R.id.btnNext)
        val btnClose = view.findViewById<ImageButton>(R.id.btnClose)

        var selectedMode = "local"

        fun updateSelectedMode(mode: String) {

            selectedMode = mode

            txtSelected.text = when (mode) {
                "local" -> "Selected: Local"
                "rush" -> "Selected: Rush"
                else -> "Selected: Local"
            }

            // Reset both images
            imgLocal.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180)
                .start()

            imgRush.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180)
                .start()

            // Animate selected image
            val selectedImage = if (mode == "local") {
                imgLocal
            } else {
                imgRush
            }

            selectedImage.animate()
                .scaleX(1.05f)
                .scaleY(1.05f)
                .setDuration(180)
                .start()
        }

        // Local selection
        imgLocal.setOnClickListener {
            updateSelectedMode("local")
        }

        // Rush selection
        imgRush.setOnClickListener {
            updateSelectedMode("rush")
        }

        // Close dialog
        btnClose.setOnClickListener {
            dialog.dismiss()
        }

        // Next button
        btnNext.setOnClickListener {

            when (selectedMode) {

                "local" -> {
                    val intent = Intent(
                        this,
                        Local_player::class.java
                    )

                    startActivity(intent)
                    dialog.dismiss()
                }

                "rush" -> {
                    dialog.dismiss()
                    showRushDialog()
                }
            }
        }

        // Default selection
        updateSelectedMode("local")

        dialog.show()

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.94f).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun showRushDialog() {
        val dialog = Dialog(this)

        val view = layoutInflater.inflate(
            R.layout.dialog_rush,
            null
        )

        dialog.setContentView(view)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(true)

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        val imgTwo = view.findViewById<ImageView>(R.id.imgTwo)
        val imgThree = view.findViewById<ImageView>(R.id.imgThree)
        val imgFour = view.findViewById<ImageView>(R.id.imgDifficultyHard)

        val txtSelected = view.findViewById<TextView>(
            R.id.txtSelectedDifficulty
        )

        val btnClose = view.findViewById<ImageButton>(
            R.id.btnCloseRush
        )

        val btnStart = view.findViewById<TextView>(
            R.id.btnStartComputerGame
        )

        var selectedMode = 2

        fun updateSelectedMode(mode: Int) {

            selectedMode = mode

            txtSelected.text = when (mode) {
                2 -> "Selected: 2P Mode"
                3 -> "Selected: 3P Mode"
                else -> "Selected: 4P Mode"
            }

            // Reset all cards
            imgTwo.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180)
                .start()

            imgThree.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180)
                .start()

            imgFour.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180)
                .start()

            // Animate selected card
            val selectedImage = when (mode) {
                2 -> imgTwo
                3 -> imgThree
                else -> imgFour
            }

            selectedImage.animate()
                .scaleX(1.05f)
                .scaleY(1.05f)
                .setDuration(180)
                .start()
        }

        imgTwo.setOnClickListener {
            updateSelectedMode(2)
        }

        imgThree.setOnClickListener {
            updateSelectedMode(3)
        }

        imgFour.setOnClickListener {
            updateSelectedMode(4)
        }

        btnClose.setOnClickListener {
            dialog.dismiss()
        }
        updateSelectedMode(2)

        btnStart.setOnClickListener {
            val intent = Intent(this, RushPage::class.java)
            intent.putExtra("PLAYER_COUNT", selectedMode)
            dialog.dismiss()

            startActivity(intent)
        }

        dialog.show()

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.94f).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun showPrankModeDialog() {
        val dialog = Dialog(this)

        val view = layoutInflater.inflate(
            R.layout.dialog_prank_mode,
            null
        )

        dialog.setContentView(view)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(true)

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        val imgOffline = view.findViewById<ImageView>(R.id.imgOffline)
        val imgOnline = view.findViewById<ImageView>(R.id.imgOnline)
        val txtSelected = view.findViewById<TextView>(R.id.txtSelectedMode)
        val btnNext = view.findViewById<TextView>(R.id.btnNext)
        val btnClose = view.findViewById<ImageButton>(R.id.btnClose)

        var selectedMode = "offline"

        fun updateSelectedMode(mode: String) {
            selectedMode = mode

            txtSelected.text = when (mode) {
                "offline" -> "Selected: Offline"
                "online" -> "Selected: Online"
                else -> "Selected: Offline"
            }

            val selectedView = when (mode) {
                "offline" -> imgOffline
                "online" -> imgOnline
                else -> imgOffline
            }

            animatePrankModeSelection(
                selectedView,
                imgOffline,
                imgOnline
            )
        }

        imgOffline.setOnClickListener {
            updateSelectedMode("offline")
        }

        imgOnline.setOnClickListener {
            updateSelectedMode("online")
        }

        btnClose.setOnClickListener {
            dialog.dismiss()
        }

        btnNext.setOnClickListener {
            if (selectedMode == "online") {
                dialog.dismiss()
                showOnlineModeDialog()
                return@setOnClickListener
            }

//            if (selectedMode == "online") {
//                showCustomToastThird("Online Mode Coming Soon!")
//                return@setOnClickListener
//            }

            val intent = Intent(this, PrankPlayer::class.java)
            intent.putExtra("prank_mode", selectedMode)
            startActivity(intent)
            dialog.dismiss()
        }

        updateSelectedMode("offline")

        dialog.show()

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.94f).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun showOnlineModeDialog() {

        val onlineDialog = Dialog(this)
        onlineDialog.setContentView(R.layout.dialog_online_mode)
        onlineDialog.setCancelable(true)
        onlineDialog.setCanceledOnTouchOutside(true)

        onlineDialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        val imgCreate = onlineDialog.findViewById<ImageView>(
            R.id.imgCreateGame
        )

        val imgJoin = onlineDialog.findViewById<ImageView>(
            R.id.imgJoinGame
        )

        val btnNext = onlineDialog.findViewById<TextView>(
            R.id.btnNextOnline
        )

        val btnClose = onlineDialog.findViewById<ImageButton>(
            R.id.btnCloseOnline
        )

        val txtSelectedMode = onlineDialog.findViewById<TextView>(
            R.id.txtSelectedMode
        )
        var selectedOnlineMode = ""
        txtSelectedMode.text = "Selected: null"

        fun updateOnlineSelection(mode: String) {
            selectedOnlineMode = mode

            txtSelectedMode.text = when (mode) {
                "create" -> "Selected: Create Game"
                "join" -> "Selected: Join Game"
                else -> ""
            }

            val selectedView = when (mode) {
                "create" -> imgCreate
                "join" -> imgJoin
                else -> null
            }

            listOf(imgCreate, imgJoin).forEach { imageView ->

                imageView.animate().cancel()

                if (imageView == selectedView) {
                    imageView.isSelected = true
                    imageView.isActivated = true

                    imageView.animate()
                        .translationY(-5f)
                        .scaleX(1.04f)
                        .scaleY(1.04f)
                        .alpha(1f)
                        .setDuration(180L)
                        .start()

                } else {
                    imageView.isSelected = false
                    imageView.isActivated = false

                    imageView.animate()
                        .translationY(0f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .alpha(0.65f)
                        .setDuration(180L)
                        .start()
                }
            }
        }

        imgCreate.setOnClickListener {
            updateOnlineSelection("create")
        }

        imgJoin.setOnClickListener {
            updateOnlineSelection("join")
        }

        btnClose.setOnClickListener {
            onlineDialog.dismiss()
        }

        btnNext.setOnClickListener {

            if (selectedOnlineMode.isEmpty()) {
                showCustomToastThird("Please select Create or Join Game")
                return@setOnClickListener
            }

            when (selectedOnlineMode) {

                "create" -> {

                    onlineDialog.dismiss()

                    val intent = Intent(
                        this@MainActivity,
                        PrankPlayer::class.java
                    ).apply {
                        putExtra("prank_mode", "online")
                    }

                    startActivity(intent)
                }

                "join" -> {
                    onlineDialog.dismiss()
                    showJoinGameDialog()
                }
            }
        }


        onlineDialog.show()

        onlineDialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.88f).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT
        )

        onlineDialog.window?.setDimAmount(0.65f)
        onlineDialog.window?.addFlags(
            WindowManager.LayoutParams.FLAG_DIM_BEHIND
        )
    }

    private fun showJoinGameDialog() {

        val joinDialog = Dialog(this)
        joinDialog.setContentView(R.layout.dialog_join_game)
        joinDialog.setCancelable(true)

        val etJoinCode = joinDialog.findViewById<EditText>(R.id.etJoinCode)
        val btnCancelJoin = joinDialog.findViewById<AppCompatButton>(R.id.btnCancelJoin)
        val btnJoinGame = joinDialog.findViewById<AppCompatButton>(R.id.btnJoinGame)

        // Allow only uppercase characters
        etJoinCode.filters = arrayOf(
            InputFilter.AllCaps(),
            InputFilter.LengthFilter(6)
        )

        btnCancelJoin.setOnClickListener {
            joinDialog.dismiss()
        }

        btnJoinGame.setOnClickListener {

            val joinCode = etJoinCode.text.toString().trim().uppercase()

            if (joinCode.isEmpty()) {
                etJoinCode.error = "Please enter game code"
                return@setOnClickListener
            }

            if (joinCode.length != 6) {
                etJoinCode.error = "Game code must be 6 characters"
                return@setOnClickListener
            }

            val currentUser = auth.currentUser

            if (currentUser == null) {
                showCustomToastThird("Please sign in first")
                return@setOnClickListener
            }

            btnJoinGame.isEnabled = false
            btnJoinGame.text = "JOINING..."

            val uid = currentUser.uid

            // Read the user's saved profile name.
            FirebaseDatabase.getInstance()
                .getReference("users")
                .child(uid)
                .child("name")
                .get()
                .addOnSuccessListener { dataSnapshot ->

                    val playerName = dataSnapshot.getValue(String::class.java)
                        ?.takeIf { it.isNotBlank() }
                        ?: currentUser.displayName
                        ?: "Player"

                    OnlinePrankRepository().joinGame(
                        joinCode = joinCode,
                        playerUid = uid,
                        playerName = playerName,

                        onSuccess = { result ->

                            joinDialog.dismiss()

                            val intent = Intent(
                                this@MainActivity,
                                OnlinePrankLobbyActivity::class.java
                            ).apply {
                                putExtra("JOIN_CODE", joinCode)
                                putExtra("GAME_ID", joinCode)
                                putExtra("HOST_UID", result.hostUid)
                                putExtra("MY_PLAYER_COLOR", result.playerColor)
                            }

                            startActivity(intent)
                        },

                        onError = { exception ->

                            btnJoinGame.isEnabled = true
                            btnJoinGame.text = "JOIN GAME"

                            showCustomToastThird(
                                exception.message ?: "Unable to join game"
                            )
                        }
                    )
                }
                .addOnFailureListener {

                    btnJoinGame.isEnabled = true
                    btnJoinGame.text = "JOIN GAME"

                    showCustomToastThird("Unable to load profile name")
                }
        }

        joinDialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        joinDialog.show()

        joinDialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.88).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    private fun animatePrankModeSelection(
        selectedView: ImageView,
        offlineView: ImageView,
        onlineView: ImageView
    ) {
        listOf(offlineView, onlineView).forEach { imageView ->
            imageView.animate().cancel()

            if (imageView == selectedView) {
                imageView.isSelected = true
                imageView.isActivated = true

                imageView.animate()
                    .translationY(-5f)
                    .scaleX(1.04f)
                    .scaleY(1.04f)
                    .alpha(1f)
                    .setDuration(180L)
                    .start()
            } else {
                imageView.isSelected = false
                imageView.isActivated = false

                imageView.animate()
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(0.65f)
                    .setDuration(180L)
                    .start()
            }
        }
    }

    private fun removeGemsListener() {
        val uid = gemsListenerUid
        val listener = gemsListener

        if (uid != null && listener != null) {
            FirebaseDatabase.getInstance()
                .getReference("users")
                .child(uid)
                .child("gems")
                .removeEventListener(listener)
        }

        gemsListener = null
        gemsListenerUid = null
    }

    // Load the current user's name and image from Realtime Database.
    private fun loadHomeProfile() {
        val txtGuestName = findViewById<TextView>(R.id.txtGuestName)
        val imgProfile = findViewById<ImageView>(R.id.imgProfile)
        val user = auth.currentUser

        if (user == null) {
            removeProfileListener()

            txtGuestName.text = "Guest User"

            val prefs = getSharedPreferences(
                "store_progress_guest",
                MODE_PRIVATE
            )

            val avatarName = prefs.getString("profileImage", null)
                ?: prefs.getString("selected_avatar_name", null)

            if (!avatarName.isNullOrBlank()) {
                showHomeAvatar(avatarName)
            } else {
                Glide.with(this).clear(imgProfile)
                imgProfile.setImageResource(R.drawable.blue_haired)
            }
            return
        }

        val defaultName = user.displayName
            ?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
                ?.takeIf { it.isNotBlank() }
            ?: "User"

        txtGuestName.text = defaultName

        val userRef = FirebaseDatabase.getInstance()
            .getReference("users")
            .child(user.uid)

        if (profileListenerUid == user.uid && profileListener != null) {
            return
        }

        removeProfileListener()

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (isFinishing || isDestroyed) return
                if (auth.currentUser?.uid != user.uid) return

                txtGuestName.text = snapshot.child("name")
                    .getValue(String::class.java)
                    ?.takeIf { it.isNotBlank() }
                    ?: defaultName

                val savedAvatar = snapshot.child("profileImage")
                    .getValue(String::class.java)

                if (!savedAvatar.isNullOrBlank()) {
                    showHomeAvatar(savedAvatar)
                    return
                }

                val oldAvatar = snapshot.child("profile/selectedAvatar")
                    .getValue(String::class.java)

                if (!oldAvatar.isNullOrBlank() &&
                    getHomeAvatarResource(oldAvatar) != null
                ) {
                    showHomeAvatar(oldAvatar)

                    userRef.updateChildren(
                        mapOf(
                            "profileImage" to oldAvatar,
                            "profileImageUrl" to null,
                            "profile/selectedAvatar" to null
                        )
                    )
                    return
                }

                val googleImageUrl = user.photoUrl?.toString()

                if (!googleImageUrl.isNullOrBlank()) {
                    Glide.with(this@MainActivity)
                        .load(googleImageUrl)
                        .placeholder(R.drawable.blue_haired)
                        .error(R.drawable.blue_haired)
                        .circleCrop()
                        .into(imgProfile)
                } else {
                    Glide.with(this@MainActivity).clear(imgProfile)
                    imgProfile.setImageResource(R.drawable.blue_haired)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                if (isFinishing || isDestroyed) return
                if (auth.currentUser?.uid != user.uid) return

                Glide.with(this@MainActivity).clear(imgProfile)
                imgProfile.setImageResource(R.drawable.blue_haired)
            }
        }

        profileListener = listener
        profileListenerUid = user.uid
        userRef.addValueEventListener(listener)
    }

    private fun showHomeAvatar(avatarName: String) {
        val imageRes = getHomeAvatarResource(avatarName)
        val imgProfile = findViewById<ImageView>(R.id.imgProfile)

        if (imageRes != null) {
            Glide.with(this).clear(imgProfile)
            imgProfile.setImageResource(imageRes)
        } else {
            Glide.with(this).clear(imgProfile)
            imgProfile.setImageResource(R.drawable.blue_haired)
        }
    }

    private fun getHomeAvatarResource(name: String): Int? {
        return when (name) {
            "Neon Blue" -> R.drawable.neon_blue
            "Emerald Hooded" -> R.drawable.emerald_hooded
            "Red & Gold" -> R.drawable.red_gold

            "Rainbow" -> R.drawable.rainbow
            "Emerald Fairy" -> R.drawable.emerald_fairy
            "Emerald Prince" -> R.drawable.emerald_prince

            "Regal Amethyst" -> R.drawable.regal_amethyst
            "Blue Haired" -> R.drawable.blue_haired
            "Enchanted Purple" -> R.drawable.enchanted_purple
            "Crimson Crowned" -> R.drawable.crimson_crowned
            "Crimson Ninja" -> R.drawable.crimson_ninja
            "Sapphire Prince" -> R.drawable.sapphire_prince
            "Cheerful Astronaut" -> R.drawable.cheerful_astronaut
            "Regal Queen" -> R.drawable.regal_queen
            "Pirate Captain" -> R.drawable.pirate_captain

            else -> null
        }
    }

    private fun removeProfileListener() {
        val uid = profileListenerUid
        val listener = profileListener

        if (uid != null && listener != null) {
            FirebaseDatabase.getInstance()
                .getReference("users")
                .child(uid)
                .removeEventListener(listener)
        }

        profileListener = null
        profileListenerUid = null
    }

    // Load locally saved settings.
    private fun loadLocalSettings() {
        isSoundOn = settingsPrefs.getBoolean("sound_on", true)
        isMusicOn = settingsPrefs.getBoolean("music_on", true)

        saveLocalSettings()
    }

    private fun saveLocalSettings() {
        settingsPrefs.edit()
            .putBoolean("sound_on", isSoundOn)
            .putBoolean("music_on", isMusicOn)
            .apply()

        MusicManager.refresh(this)
    }

    // Save settings locally and remotely when signed in.
    private fun persistSettings() {
        saveLocalSettings()

        val user = auth.currentUser ?: return
        val settings = mapOf<String, Any>(
            "soundOn" to isSoundOn,
            "musicOn" to isMusicOn,
        )

        FirebaseDatabase.getInstance()
            .reference
            .child("users")
            .child(user.uid)
            .child("settings")
            .updateChildren(settings)
            .addOnFailureListener {
            }
    }

    // Restore Firebase settings or upload local settings for a new account.
    private fun syncSettingsWithFirebase() {
        val user = auth.currentUser ?: return
        val settingsRef = FirebaseDatabase.getInstance()
            .reference
            .child("users")
            .child(user.uid)
            .child("settings")

        settingsLoadListener?.let { oldListener ->
            settingsRef.removeEventListener(oldListener)
        }

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (auth.currentUser?.uid != user.uid) return

                if (!snapshot.exists()) {
                    persistSettings()
                    return
                }

                snapshot.child("soundOn")
                    .getValue(Boolean::class.java)
                    ?.let { isSoundOn = it }

                snapshot.child("musicOn")
                    .getValue(Boolean::class.java)
                    ?.let { isMusicOn = it }

                saveLocalSettings()
                refreshSettingsUi()
            }

            override fun onCancelled(error: DatabaseError) {
                // Local settings remain available.
            }
        }

        settingsLoadListener = listener
        settingsRef.addListenerForSingleValueEvent(listener)
    }

    private fun refreshSettingsUi() {
        settingsDialog?.let { dialog ->
            if (dialog.isShowing) {
                dialog.findViewById<ImageView>(R.id.btnSound)?.let {
                    updateSoundImage(it)
                }

                dialog.findViewById<ImageView>(R.id.btnMusic)?.let {
                    updateMusicImage(it)
                }
            }
        }
    }

    // Settings dialog and automatic close.
    private fun resetSettingsTimer() {
        settingsHandler.removeCallbacks(autoCloseSettings)

        if (settingsDialog?.isShowing == true) {
            settingsHandler.postDelayed(autoCloseSettings, 9_000L)
        }
    }

    private fun showSettingsDialog() {
        if (settingsDialog?.isShowing == true) return

        settingsHandler.removeCallbacks(autoCloseSettings)

        val dialog = Dialog(this)
        settingsDialog = dialog

        dialog.setContentView(R.layout.dialog_settings)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(false)

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        dialog.show()

        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        dialog.window?.setDimAmount(0.55f)
        dialog.window?.addFlags(
            WindowManager.LayoutParams.FLAG_DIM_BEHIND
        )

        dialog.window?.decorView?.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                resetSettingsTimer()
            }
            false
        }

        dialog.findViewById<ImageButton>(
            R.id.btnCloseSettings
        )?.setOnClickListener {
            settingsHandler.removeCallbacks(autoCloseSettings)
            dialog.dismiss()
        }

        setupSoundToggle(dialog)
        setupMusicToggle(dialog)
        setupDeleteAccount(dialog)
        setupPrivacyPolicy(dialog)


        dialog.findViewById<LinearLayout>(R.id.btnBoards)?.setOnClickListener {
            resetSettingsTimer()
            ThemePicker(this).showBoards()
        }

        dialog.findViewById<LinearLayout>(R.id.btnDice)?.setOnClickListener {
            resetSettingsTimer()
            ThemePicker(this).showDice()
        }

        dialog.setOnDismissListener {
            settingsHandler.removeCallbacks(autoCloseSettings)

            if (settingsDialog === dialog) {
                settingsDialog = null
            }
        }

        resetSettingsTimer()
    }

    private fun setupDeleteAccount(dialog: Dialog) {

        val btnDeleteAccount = dialog.findViewById<LinearLayout>(
            R.id.btnDeleteAccount
        ) ?: return

        addClickAnimation(btnDeleteAccount)

        btnDeleteAccount.setOnClickListener {

            resetSettingsTimer()

            val emailIntent = Intent(Intent.ACTION_SENDTO).apply {

                // Same pattern as the working Feedback email.
                data = Uri.parse("mailto:")

                putExtra(
                    Intent.EXTRA_EMAIL,
                    arrayOf("vmpk77@gmail.com")
                )

                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Account and Data Deletion Request - Ludo : Prank With Friends"
                )

                putExtra(
                    Intent.EXTRA_TEXT,
                    """
Hello Developer,

I would like to request the deletion of my Ludo : Prank With Friends account and all associated personal data.

My registered email address:
[Enter your registered email address]

Please verify my request and delete my account and associated personal data.

Thank you.
                """.trimIndent()
                )
            }

            try {
                startActivity(emailIntent)

            } catch (e: ActivityNotFoundException) {

                showCustomToastThird("No email app found")
            }
        }
    }

    private fun setupPrivacyPolicy(dialog: Dialog) {
        val btnPrivacyPolicy = dialog.findViewById<TextView>(
            R.id.btnPrivacyPolicy
        ) ?: return

        addClickAnimation(btnPrivacyPolicy)

        btnPrivacyPolicy.setOnClickListener {
            resetSettingsTimer()

            val privacyUrl = "https://sites.google.com/view/ludoprank/home"

            val chromeIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse(privacyUrl)
            ).apply {
                setPackage("com.android.chrome")
            }

            try {
                startActivity(chromeIntent)
            } catch (e: ActivityNotFoundException) {
                try {
                    startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(privacyUrl)
                        )
                    )
                } catch (browserError: ActivityNotFoundException) {
                    showCustomToastThird("No browser app found")
                }
            }
        }
    }

    // Sound toggle.
    private fun setupSoundToggle(dialog: Dialog) {
        val image = dialog.findViewById<ImageView>(
            R.id.btnSound
        ) ?: return

        updateSoundImage(image)

        image.setOnClickListener {
            resetSettingsTimer()
            isSoundOn = !isSoundOn
            updateSoundImage(image)
            persistSettings()
        }
    }

    private fun updateSoundImage(imageView: ImageView) {
        imageView.setImageResource(
            if (isSoundOn) {
                R.drawable.ic_sound
            } else {
                R.drawable.ic_sound_off
            }
        )
    }

    // Music toggle.

    private fun setupMusicToggle(dialog: Dialog) {
        val image = dialog.findViewById<ImageView>(
            R.id.btnMusic
        ) ?: return

        updateMusicImage(image)

        image.setOnClickListener {
            resetSettingsTimer()
            isMusicOn = !isMusicOn
            updateMusicImage(image)
            persistSettings()
        }
    }

    private fun updateMusicImage(imageView: ImageView) {
        imageView.setImageResource(
            if (isMusicOn) {
                R.drawable.ic_music
            } else {
                R.drawable.ic_music_off
            }
        )
    }

    private fun showCustomToastThird(message: String) {
        val inflater = layoutInflater

        val layout = inflater.inflate(
            R.layout.item_toast_setting_browser,
            findViewById(android.R.id.content),
            false
        )

        val toastMessage = layout.findViewById<TextView>(
            R.id.toastMessage
        )

        toastMessage.text = message

        Toast(this).apply {
            duration = Toast.LENGTH_SHORT
            view = layout
            setGravity(
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
                0,
                120
            )
        }.show()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        settingsHandler.removeCallbacks(autoCloseSettings)

        settingsDialog?.dismiss()
        settingsDialog = null

        removeProfileListener()
        removeGemsListener()

        settingsLoadListener?.let { listener ->
            auth.currentUser?.uid?.let { uid ->
                FirebaseDatabase.getInstance()
                    .reference
                    .child("users")
                    .child(uid)
                    .child("settings")
                    .removeEventListener(listener)
            }
        }

        settingsLoadListener = null

        super.onDestroy()
    }

    private fun animateDifficultySelection(
        selectedView: ImageView,
        easyView: ImageView,
        mediumView: ImageView,
        hardView: ImageView
    ) {
        val views = listOf(easyView, mediumView, hardView)

        views.forEach { view ->
            view.animate().cancel()

            if (view == selectedView) {
                view.isSelected = true
                view.isActivated = true

                view.animate()
                    .translationY(-5f)
                    .scaleX(1.04f)
                    .scaleY(1.04f)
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
                    .alpha(0.65f)
                    .setDuration(180L)
                    .start()
            }
        }
    }

    private fun addClickAnimation(view: View) {
        view.isClickable = true
        view.isHapticFeedbackEnabled = true

        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate()
                        .scaleX(0.94f)
                        .scaleY(0.94f)
                        .alpha(0.85f)
                        .setDuration(90)
                        .start()
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .alpha(1f)
                        .setDuration(130)
                        .start()

                    if (event.action == MotionEvent.ACTION_UP) {
                        v.performClick()
                    }
                }
            }

            true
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

}