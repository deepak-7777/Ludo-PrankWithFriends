package com.deepakdk.ludomaster.presentation

import android.app.Dialog
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deepakdk.ludomaster.MusicManager
import com.deepakdk.ludomaster.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener

data class AvatarItem(
    val name: String,
    val imageRes: Int,
    val adProgress: String = "0/5",
    val isUnlockedByDefault: Boolean = false
)

class StoreActivity : AppCompatActivity() {

    private lateinit var storeScrollView: NestedScrollView
    private lateinit var adapter: StoreAdapter
    private lateinit var tabAvatar: TextView
    private lateinit var tabGems: TextView
    private lateinit var tabDice: TextView
    private lateinit var tabBoard: TextView
    private lateinit var auth: FirebaseAuth
    private lateinit var localPrefs: android.content.SharedPreferences
    private lateinit var txtGemBalance: TextView
    private var currentTab = "avatar"
    private var userRef: DatabaseReference? = null
    private var userDataListener: ValueEventListener? = null
    private var gemBalanceRef: DatabaseReference? = null
    private var gemBalanceListener: ValueEventListener? = null
    private var gemBalance = 0
    private val progressMap = mutableMapOf<String, Int>()
    private val unlockedMap = mutableMapOf<String, Boolean>()
    private val purchasedMap = mutableMapOf<String, Boolean>()
    private val remainingPromoVideos = mutableListOf<String>()
    private var lastPlayedPromoVideo: String? = null

    private val avatarList = listOf(
        AvatarItem("Neon Blue", R.drawable.neon_blue, "0/5"),
        AvatarItem("Emerald Hooded", R.drawable.emerald_hooded, "0/5"),
        AvatarItem("Red & Gold", R.drawable.red_gold, "0/5"),

        AvatarItem("Rainbow", R.drawable.rainbow, "0/10"),
        AvatarItem("Emerald Fairy", R.drawable.emerald_fairy, "0/10"),
        AvatarItem("Emerald Prince", R.drawable.emerald_prince, "0/10"),

        AvatarItem("Regal Amethyst", R.drawable.regal_amethyst, isUnlockedByDefault = true),
        AvatarItem("Blue Haired", R.drawable.blue_haired, isUnlockedByDefault = true),
        AvatarItem("Enchanted Purple", R.drawable.enchanted_purple, isUnlockedByDefault = true),
        AvatarItem("Crimson Crowned", R.drawable.crimson_crowned, isUnlockedByDefault = true),
        AvatarItem("Crimson Ninja", R.drawable.crimson_ninja, isUnlockedByDefault = true),
        AvatarItem("Sapphire Prince", R.drawable.sapphire_prince, isUnlockedByDefault = true),
        AvatarItem("Cheerful Astronaut ", R.drawable.cheerful_astronaut, isUnlockedByDefault = true),
        AvatarItem("Regal Queen", R.drawable.regal_queen, isUnlockedByDefault = true),
        AvatarItem("Pirate Captain", R.drawable.pirate_captain, isUnlockedByDefault = true)
    )

    private val gemList = listOf(
        AvatarItem("5 Gems", R.drawable.ads, "Watch Ad"),
        AvatarItem("100 Gems", R.drawable.jems, "₹50.00"),
        AvatarItem("300 Gems", R.drawable.jem, "₹100.00")
    )

    private val diceList = listOf(
        AvatarItem("Classic Dice", R.drawable.dice_1_classic_ivory, "Watch Ad", true),
        AvatarItem("Ruby Red", R.drawable.dice_2_ruby_red, "Watch Ad"),
        AvatarItem("Royal Gold", R.drawable.dice_4_royal_gold, "Watch Ad"),
        AvatarItem("Mandala Teal", R.drawable.dice_5_mandala_teal, "Watch Ad"),
        AvatarItem("Neon Midnight", R.drawable.dice_3_neon_midnight, "Watch Ad"),
        AvatarItem("Emerald Jade", R.drawable.dice_6_emerald_jade, "Watch Ad")
    )

    private val boardList = listOf(
        AvatarItem("Classic Board", R.drawable.board_players, "Watch Ad", true),
        AvatarItem("Pastel Board", R.drawable.board_3, "Watch Ad"),
        AvatarItem("Emerald Jade", R.drawable.board_8_emerald_jade, "Watch Ad"),
        AvatarItem("Neon Night", R.drawable.board_2, "Watch Ad")
    )

    private fun requiredGems(type: String, item: AvatarItem): Int {
        if (item.isUnlockedByDefault) return 0

        return when (type) {
            "avatar" -> when (item.name) {
                "Neon Blue", "Emerald Hooded", "Red & Gold" -> 30
                "Rainbow", "Emerald Fairy", "Emerald Prince" -> 50
                else -> 70
            }

            "dice" -> when (item.name) {
                "Ruby Red" -> 60
                "Neon Midnight", "Emerald Jade" -> 100
                else -> 80
            }

            "board" -> when (item.name) {
                "Neon Night" -> 100
                 "Pastel Board" -> 60
                else -> 80
            }

            else -> 0
        }
    }

    private fun requiredAds(type: String, item: AvatarItem): Int {
        if (item.isUnlockedByDefault) return 0

        return when (type) {
            "avatar" -> when (item.name) {
                "Neon Blue", "Emerald Hooded", "Red & Gold" -> 5
                "Rainbow", "Emerald Fairy", "Emerald Prince" -> 10
                else -> 0
            }

            "dice" -> when (item.name) {
                "Ruby Red", "Royal Gold" -> 10
                "Neon Midnight", "Mandala Teal", "Emerald Jade" -> 15
                else -> 0
            }

            "board" -> when (item.name) {
                "Pastel Board" -> 10
                "Neon Night", "Emerald Jade"-> 15
                else -> 0
            }

            else -> 0
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_store)

        auth = FirebaseAuth.getInstance()

        val user = auth.currentUser

        // Guest and each signed-in account have separate local storage.
        val prefsName = if (user == null) {
            "store_progress_guest"
        } else {
            "store_progress_${user.uid}"
        }

        localPrefs = getSharedPreferences(prefsName, MODE_PRIVATE)

        // Never use a guest balance as a signed-in user's balance.
        gemBalance = if (user == null) {
            localPrefs.getInt("gem_balance", 0)
        } else {
            0
        }

        setupWindowInsets()
        setupViews()
        updateGemBalanceUI()
        setupTransparentStatusBar()
        setupRecyclerView()
        setupClickListeners()


        if (user == null) {
            loadSavedProgress()
        } else {
            clearProgressMaps()
        }

        showTab(intent.getStringExtra("open_tab") ?: "avatar")

        if (user != null) {
            syncProgressFromFirebase()
            syncGemBalanceFromFirebase()
        }
    }

    private fun clearProgressMaps() {
        progressMap.clear()
        unlockedMap.clear()
        purchasedMap.clear()
    }

    private fun isGuest(): Boolean {
        return auth.currentUser == null
    }

    private fun setupWindowInsets() {
        val root = findViewById<View>(R.id.storeRoot)

        val left = root.paddingLeft
        val top = root.paddingTop
        val right = root.paddingRight
        val bottom = root.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                left + bars.left,
                top + bars.top,
                right + bars.right,
                bottom + bars.bottom
            )

            insets
        }

        ViewCompat.requestApplyInsets(root)
    }

    private fun setupViews() {
        storeScrollView = findViewById(R.id.storeScrollView)
        tabAvatar = findViewById(R.id.tabAvatar)
        tabGems = findViewById(R.id.tabGems)
        tabDice = findViewById(R.id.tabDice)
        tabBoard = findViewById(R.id.tabBoard)
        txtGemBalance = findViewById(R.id.txtGemBalance)
    }

    private fun updateGemBalanceUI() {
        txtGemBalance.text = gemBalance.toString()
    }

    private fun setupRecyclerView() {
        val recyclerView = findViewById<RecyclerView>(R.id.rvAvatars)

        recyclerView.layoutManager = GridLayoutManager(this, 3)
        recyclerView.isNestedScrollingEnabled = false
        recyclerView.setHasFixedSize(false)

        adapter = StoreAdapter(emptyList(), "avatar") { item ->
            showItemDialog(item)
        }

        recyclerView.adapter = adapter

        val spacing = (5 * resources.displayMetrics.density).toInt()

        recyclerView.addItemDecoration(
            object : RecyclerView.ItemDecoration() {
                override fun getItemOffsets(
                    outRect: Rect,
                    view: View,
                    parent: RecyclerView,
                    state: RecyclerView.State
                ) {
                    outRect.set(spacing, spacing, spacing, spacing)
                }
            }
        )
    }

    private fun setupClickListeners() {
        tabAvatar.setOnClickListener {
            showTab("avatar")
        }

        tabGems.setOnClickListener {
            showTab("gems")
        }

        tabDice.setOnClickListener {
            showTab("dice")
        }

        tabBoard.setOnClickListener {
            showTab("board")
        }

        findViewById<ImageView>(R.id.btnBack).setOnClickListener {
            finish()
        }

        findViewById<TextView>(R.id.btnAddCoins).setOnClickListener {
            showTab("gems")
        }
    }

    private fun showTab(type: String) {
        currentTab = type

        val items = when (type) {
            "gems" -> gemList
            "dice" -> diceList
            "board" -> boardList
            else -> avatarList
        }

        adapter.updateItems(
            items.map { item ->
                decorateItem(item, type)
            },
            type
        )

        updateTabAppearance(type)

        storeScrollView.post {
            storeScrollView.scrollTo(0, 0)
        }
    }

    private fun updateTabAppearance(selectedTab: String) {
        val tabs = listOf(
            tabAvatar to "avatar",
            tabGems to "gems",
            tabDice to "dice",
            tabBoard to "board"
        )

        tabs.forEach { (tab, type) ->
            val selected = type == selectedTab

            tab.setBackgroundResource(
                if (selected) {
                    R.drawable.bg_yellow_button
                } else {
                    R.drawable.bg_tab_unselected
                }
            )

            tab.setTextColor(
                if (selected) {
                    android.graphics.Color.WHITE
                } else {
                    android.graphics.Color.rgb(213, 227, 255)
                }
            )
        }
    }

    private fun itemKey(type: String, item: AvatarItem): String {
        return "${type}_${item.name}"
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
    }

    private var purchaseInProgress = false

    private fun purchaseWithGems(
        type: String,
        item: AvatarItem,
        onResult: (Boolean) -> Unit
    ) {
        if (purchaseInProgress) return

        val key = itemKey(type, item)
        val price = requiredGems(type, item)

        if (price <= 0) {
            return
        }

        if (item.isUnlockedByDefault || isUnlocked(type, item)) {
            return
        }

        val user = auth.currentUser

        // Guest purchase: use only the Guest's local balance.
        if (user == null) {
            if (gemBalance < price) {
                return
            }

            gemBalance -= price
            unlockedMap[key] = true
            purchasedMap[key] = true

            if (type == "board") {
                syncPublicBoardUnlock(
                    key = key,
                    isUnlocked = true
                )
            }

            localPrefs.edit()
                .putInt("gem_balance", gemBalance)
                .putBoolean("unlocked_$key", true)
                .putBoolean("purchased_$key", true)
                .apply()

            updateGemBalanceUI()
            showTab(type)

            onResult(true)
            return
        }

        // Signed-in purchase: Firebase is the source of truth.
        purchaseInProgress = true

        val userRef = FirebaseDatabase.getInstance()
            .getReference("users")
            .child(user.uid)

        userRef.runTransaction(object : Transaction.Handler {

            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val gems = currentData.child("gems").getValue(Int::class.java) ?: 0
                val alreadyPurchased = currentData
                    .child("store")
                    .child("purchased")
                    .child(key)
                    .getValue(Boolean::class.java) ?: false

                val alreadyUnlocked = currentData
                    .child("store")
                    .child("unlocked")
                    .child(key)
                    .getValue(Boolean::class.java) ?: false

                val adProgress = currentData
                    .child("store")
                    .child("progress")
                    .child(key)
                    .getValue(Int::class.java) ?: 0

                val limit = requiredAds(type, item)

                if (alreadyPurchased || alreadyUnlocked ||
                    (limit > 0 && adProgress >= limit) ||
                    gems < price
                ) {
                    return Transaction.abort()
                }

                currentData.child("gems").value = gems - price
                currentData.child("store").child("unlocked").child(key).value = true
                currentData.child("store").child("purchased").child(key).value = true

                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                snapshot: DataSnapshot?
            ) {
                purchaseInProgress = false

                if (auth.currentUser?.uid != user.uid) return

                if (!committed || snapshot == null) {
                    val latestGems = snapshot?.child("gems")?.getValue(Int::class.java)
                        ?: gemBalance

                    gemBalance = latestGems
                    updateGemBalanceUI()

                    return
                }

                gemBalance = snapshot.child("gems").getValue(Int::class.java) ?: 0
                unlockedMap[key] = true
                purchasedMap[key] = true

                localPrefs.edit()
                    .putInt("gem_balance", gemBalance)
                    .putBoolean("unlocked_$key", true)
                    .putBoolean("purchased_$key", true)
                    .apply()

                updateGemBalanceUI()
                showTab(type)

                onResult(true)
            }
        })
    }

    private fun showCustomToast(message: String) {
        val inflater = layoutInflater

        val layout = inflater.inflate(
            R.layout.item_toast_store,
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

    private fun isUnlocked(type: String, item: AvatarItem): Boolean {
        if (item.isUnlockedByDefault) return true

        val key = itemKey(type, item)
        val limit = requiredAds(type, item)

        return unlockedMap[key] == true ||
                purchasedMap[key] == true ||
                (limit > 0 && (progressMap[key] ?: 0) >= limit)
    }

    private fun decorateItem(
        item: AvatarItem,
        type: String
    ): AvatarItem {
        if (type == "gems") return item

        val key = itemKey(type, item)
        val limit = requiredAds(type, item)

        if (item.isUnlockedByDefault || isUnlocked(type, item)) {
            return item.copy(
                adProgress = if (limit > 0) {
                    "$limit/$limit"
                } else {
                    item.adProgress
                }
            )
        }

        return if (limit > 0) {
            item.copy(adProgress = "${progressMap[key] ?: 0}/$limit")
        } else {
            item
        }
    }

    private fun allStoreItems(): List<Pair<String, List<AvatarItem>>> {
        return listOf(
            "avatar" to avatarList,
            "gems" to gemList,
            "dice" to diceList,
            "board" to boardList
        )
    }

    private fun loadSavedProgress() {
        allStoreItems().forEach { (type, items) ->
            items.forEach { item ->
                val key = itemKey(type, item)

                progressMap[key] = localPrefs.getInt(
                    "progress_$key",
                    0
                )

                unlockedMap[key] = localPrefs.getBoolean(
                    "unlocked_$key",
                    false
                )

                purchasedMap[key] = localPrefs.getBoolean(
                    "purchased_$key",
                    false
                )

                val limit = requiredAds(type, item)

                if (limit > 0 && (progressMap[key] ?: 0) >= limit) {
                    unlockedMap[key] = true
                }
            }
        }
    }

    private fun syncProgressFromFirebase() {
        val user = auth.currentUser ?: return

        val ref = FirebaseDatabase.getInstance()
            .getReference("users")
            .child(user.uid)
            .child("store")

        userRef = ref

        val listener = object : ValueEventListener {

            override fun onDataChange(snapshot: DataSnapshot) {
                if (auth.currentUser?.uid != user.uid) return

                val progressSnapshot = snapshot.child("progress")
                val unlockedSnapshot = snapshot.child("unlocked")
                val purchasedSnapshot = snapshot.child("purchased")

                // Start fresh: do not merge guest or previous local state.
                clearProgressMaps()

                allStoreItems().forEach { (type, items) ->
                    items.forEach { item ->
                        val key = itemKey(type, item)

                        val remoteProgress = progressSnapshot
                            .child(key)
                            .getValue(Int::class.java) ?: 0

                        val remoteUnlocked = unlockedSnapshot
                            .child(key)
                            .getValue(Boolean::class.java) ?: false

                        val remotePurchased = purchasedSnapshot
                            .child(key)
                            .getValue(Boolean::class.java) ?: false

                        val limit = requiredAds(type, item)

                        progressMap[key] = remoteProgress
                        unlockedMap[key] = remoteUnlocked ||
                                (limit > 0 && remoteProgress >= limit)
                        purchasedMap[key] = remotePurchased

                        // Cache only this signed-in user's Firebase data.
                        saveLocalItem(key)
                    }
                }
                showTab(currentTab)
                syncAllPublicBoardUnlocks()
            }

            override fun onCancelled(error: DatabaseError) {

            }
        }

        userDataListener = listener
        ref.addValueEventListener(listener)
    }
    private fun saveLocalItem(key: String) {
        localPrefs.edit()
            .putInt("progress_$key", progressMap[key] ?: 0)
            .putBoolean("unlocked_$key", unlockedMap[key] == true)
            .putBoolean("purchased_$key", purchasedMap[key] == true)
            .apply()
    }

    private fun saveItemState(key: String) {
        // Save only in the current identity's preferences.
        saveLocalItem(key)

        val user = auth.currentUser ?: return
        val ref = userRef ?: return

        // Do not write to another account's path.
        if (userRef != FirebaseDatabase.getInstance()
                .getReference("users")
                .child(user.uid)
                .child("store")
        ) {
            return
        }

        val values = mapOf(
            "progress/$key" to (progressMap[key] ?: 0),
            "unlocked/$key" to (unlockedMap[key] == true),
            "purchased/$key" to (purchasedMap[key] == true)
        )

        ref.updateChildren(values)
    }

    // Sync final board unlock status for online Prank Mode.
    private fun syncPublicBoardUnlock(
        key: String,
        isUnlocked: Boolean
    ) {
        val user = auth.currentUser ?: return

        // Only board items should be published.
        if (!key.startsWith("board_")) return

        FirebaseDatabase.getInstance()
            .getReference("publicBoardUnlocks")
            .child(user.uid)
            .child(key)
            .setValue(isUnlocked)
            .addOnFailureListener { exception ->
                android.util.Log.e(
                    "PUBLIC_BOARD_UNLOCK",
                    "Failed to sync $key",
                    exception
                )
            }
    }

    private fun syncAllPublicBoardUnlocks() {
        val user = auth.currentUser ?: return
        val publicRef = FirebaseDatabase.getInstance()
            .getReference("publicBoardUnlocks")
            .child(user.uid)

        val boardKeys = listOf(
            "board_pastel_board",
            "board_emerald_jade",
            "board_neon_night"
        )

        val updates = mutableMapOf<String, Any>()
        boardKeys.forEach { key ->

            val unlocked =
                (unlockedMap[key] == true) ||
                        (purchasedMap[key] == true) ||
                        ((progressMap[key] ?: 0) >= when (key) {
                            "board_pastel_board" -> 10
                            "board_emerald_jade" -> 15
                            "board_neon_night" -> 15
                            else -> Int.MAX_VALUE
                        })

            updates[key] = unlocked
        }

        publicRef.updateChildren(updates)
            .addOnFailureListener { exception ->

                android.util.Log.e(
                    "PUBLIC_BOARD_UNLOCK",
                    "Failed to sync existing board unlocks",
                    exception
                )
            }
    }

    // Reads and synchronizes the total Gems balance.
    private fun syncGemBalanceFromFirebase() {
        val user = auth.currentUser ?: return

        val ref = FirebaseDatabase.getInstance()
            .getReference("users")
            .child(user.uid)
            .child("gems")

        gemBalanceRef = ref

        val listener = object : ValueEventListener {

            override fun onDataChange(snapshot: DataSnapshot) {
                if (auth.currentUser?.uid != user.uid) return

                // Firebase is authoritative for signed-in users.
                gemBalance = snapshot.getValue(Int::class.java) ?: 0

                localPrefs.edit()
                    .putInt("gem_balance", gemBalance)
                    .apply()

                updateGemBalanceUI()
                showTab(currentTab)
            }

            override fun onCancelled(error: DatabaseError) {

            }
        }

        gemBalanceListener = listener
        ref.addValueEventListener(listener)
    }

    // Adds Gems to the existing balance; it never replaces the balance.
    private fun addGems(amount: Int) {
        if (amount <= 0) return

        val user = auth.currentUser

        // Guest rewards stay local and are never uploaded to an account.
        if (user == null) {
            gemBalance += amount

            localPrefs.edit()
                .putInt("gem_balance", gemBalance)
                .apply()

            updateGemBalanceUI()
            showTab(currentTab)

            return
        }

        // Signed-in rewards are written only to that user's Firebase balance.
        val ref = FirebaseDatabase.getInstance()
            .getReference("users")
            .child(user.uid)
            .child("gems")

        ref.runTransaction(object : Transaction.Handler {

            override fun doTransaction(
                currentData: MutableData
            ): Transaction.Result {
                val currentValue =
                    currentData.getValue(Int::class.java) ?: 0

                currentData.value = currentValue + amount

                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                snapshot: DataSnapshot?
            ) {
                if (auth.currentUser?.uid != user.uid) return

                if (error != null || !committed) {
                    return
                }

                gemBalance = snapshot?.getValue(Int::class.java) ?: gemBalance

                localPrefs.edit()
                    .putInt("gem_balance", gemBalance)
                    .apply()

                updateGemBalanceUI()
            }
        })
    }

    private fun showItemDialog(item: AvatarItem) {
        val selectedTab = currentTab

        // Gems use their own actions instead of the avatar unlock dialog.
        if (selectedTab == "gems") {
            when (item.name) {
                "5 Gems" -> {
                    playRandomPromoVideo {
                        addGems(5)
                    }
                }

                "100 Gems", "300 Gems" -> {
                    showCustomToast("Currently unavailable !")
                }
            }
            return
        }

        val key = itemKey(selectedTab, item)
        val limit = requiredAds(selectedTab, item)

        val dialogView = layoutInflater.inflate(
            R.layout.dialog_avatar_details,
            null
        )

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        dialogView.findViewById<TextView>(
            R.id.txtDialogAvatarName
        ).text = item.name

        dialogView.findViewById<ImageView>(
            R.id.imgDialogAvatar
        ).setImageResource(item.imageRes)

        val adButton = dialogView.findViewById<LinearLayout>(
            R.id.btnDialogWatchAd
        )

        val gemsButton = dialogView.findViewById<LinearLayout>(
            R.id.btnDialogGems
        )

        val progressText = dialogView.findViewById<TextView>(
            R.id.txtDialogAdProgress
        )

        fun refreshDialogState() {
            val count = if (limit > 0) {
                minOf(progressMap[key] ?: 0, limit)
            } else {
                0
            }

            val price = requiredGems(selectedTab, item)

            progressText.text = if (limit > 0) {
                "$count/$limit"
            } else {
                item.adProgress
            }

            val hidden = item.isUnlockedByDefault ||
                    isUnlocked(selectedTab, item)

            if (hidden) {
                adButton.visibility = View.GONE
                gemsButton.visibility = View.GONE
                return
            }

            gemsButton.visibility = View.VISIBLE

            // Hide the video option when the user can afford the item.
            adButton.visibility = if (gemBalance >= price) {
                View.GONE
            } else {
                View.VISIBLE
            }

            // Update the existing button label without requiring a new XML ID.
            fun updateButtonLabel(view: View): Boolean {
                if (view is TextView) {
                    view.text = "$price Gems"
                    return true
                }

                if (view is ViewGroup) {
                    for (i in 0 until view.childCount) {
                        if (updateButtonLabel(view.getChildAt(i))) {
                            return true
                        }
                    }
                }

                return false
            }

            updateButtonLabel(gemsButton)
        }

        refreshDialogState()

        dialogView.findViewById<ImageButton>(
            R.id.btnCloseAvatar
        ).setOnClickListener {
            dialog.dismiss()
        }

        adButton.setOnClickListener {
            if (limit <= 0) {

            } else if (isUnlocked(selectedTab, item)) {
                refreshDialogState()
                showTab(selectedTab)
            } else {
                playRandomPromoVideo {
                    val currentCount = progressMap[key] ?: 0
                    val newCount = minOf(currentCount + 1, limit)

                    progressMap[key] = newCount

                    if (newCount >= limit) {
                        unlockedMap[key] = true
                    }
                    if (selectedTab == "board") {
                        syncPublicBoardUnlock(
                            key = key,
                            isUnlocked = isUnlocked(selectedTab, item)
                        )
                    }
                    saveItemState(key)

                    refreshDialogState()
                    showTab(selectedTab)
                }
            }
        }

        gemsButton.setOnClickListener {
            val price = requiredGems(selectedTab, item)

            if (gemBalance < price) {
                return@setOnClickListener
            }

            purchaseWithGems(selectedTab, item) { success ->
                if (success && !isFinishing && !isDestroyed) {
                    dialog.dismiss()
                }
            }
        }

        dialog.show()

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }
    private var isPromoVideoLoading = false


    private fun playRandomPromoVideo(onVideoCompleted: () -> Unit) {
        if (isPromoVideoLoading) return
        isPromoVideoLoading = true

        FirebaseDatabase.getInstance()
            .getReference("appConfig")
            .child("videos")
            .get()
            .addOnSuccessListener { snapshot ->
                isPromoVideoLoading = false

                val videoUrls = snapshot.children.mapNotNull { child ->
                    child.getValue(String::class.java)
                        ?.takeIf {
                            it.isNotBlank() &&
                                    it.startsWith("https://")
                        }
                }.distinct()

                if (videoUrls.isEmpty()) {
                    showCustomToast("No videos available!")
                    return@addOnSuccessListener
                }
                remainingPromoVideos.retainAll(videoUrls.toSet())

                if (remainingPromoVideos.isEmpty()) {
                    remainingPromoVideos.addAll(videoUrls.shuffled())

                    if (remainingPromoVideos.size > 1 &&
                        remainingPromoVideos.first() == lastPlayedPromoVideo
                    ) {
                        val first = remainingPromoVideos[0]
                        remainingPromoVideos[0] = remainingPromoVideos[1]
                        remainingPromoVideos[1] = first
                    }
                }
                val selectedVideo = remainingPromoVideos.removeAt(0)

                lastPlayedPromoVideo = selectedVideo
                playVideoUrl(selectedVideo, onVideoCompleted)
            }
            .addOnFailureListener {
                isPromoVideoLoading = false
                showCustomToast("Unable to load video!")
            }
    }

    private fun playVideoUrl(
        videoUrl: String,
        onVideoCompleted: () -> Unit
    ) {

        val dialogView = layoutInflater.inflate(
            R.layout.dialog_video,
            null
        )

        val dialog = Dialog(this)
        dialog.setContentView(dialogView)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)

        val player = dialogView.findViewById<FullScreenVideoView>(
            R.id.testVideoView
        )

        val countdown = dialogView.findViewById<TextView>(
            R.id.txtAdCountdown
        )

        val closeButton = dialogView.findViewById<TextView>(
            R.id.btnCloseTestAd
        )

        val loadingLayout = dialogView.findViewById<LinearLayout>(
            R.id.layoutVideoLoading
        )

        val progressVideoLoading = dialogView.findViewById<View>(
            R.id.progressVideoLoading
        )

        loadingLayout.visibility = View.VISIBLE
        progressVideoLoading.visibility = View.VISIBLE

        val handler = Handler(Looper.getMainLooper())

        var playbackStarted = false
        var completed = false
        var secondsLeft = 18
        var resultDelivered = false

        countdown.visibility = View.VISIBLE
        countdown.text = secondsLeft.toString()

        closeButton.visibility = View.GONE
        closeButton.isEnabled = false

        val countdownTask = object : Runnable {
            override fun run() {

                if (completed || !dialog.isShowing) return

                secondsLeft--

                if (secondsLeft > 0) {
                    countdown.text = secondsLeft.toString()
                    handler.postDelayed(this, 1000L)
                } else {
                    countdown.visibility = View.GONE
                }
            }
        }

        closeButton.setOnClickListener {
            if (completed && !resultDelivered) {

                resultDelivered = true

                handler.removeCallbacks(countdownTask)
                dialog.dismiss()

                onVideoCompleted()
            }
        }

        // Play the selected Cloudinary video URL.
        player.setVideoURI(Uri.parse(videoUrl))

        player.setOnPreparedListener { mediaPlayer ->
            playbackStarted = true
            loadingLayout.visibility = View.GONE
            player.start()
            handler.postDelayed(countdownTask, 1000L)
        }

        player.setOnCompletionListener {
            completed = true

            handler.removeCallbacks(countdownTask)
            countdown.visibility = View.GONE

            closeButton.visibility = View.VISIBLE
            closeButton.isEnabled = true
            closeButton.text = "✕"
        }

        player.setOnErrorListener { _, what, extra ->
            loadingLayout.visibility = View.GONE
            handler.removeCallbacks(countdownTask)

            dialog.dismiss()
            showCustomToast("Unable to play video!")
            true
        }

        dialog.setOnDismissListener {
            handler.removeCallbacks(countdownTask)

            if (playbackStarted) {
                player.stopPlayback()
            }
            MusicManager.onVideoFinished()
        }

        MusicManager.onVideoStarted()
        dialog.show()

        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.black)

            setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT
            )

            setFlags(
                WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN
            )

            decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    )
        }
    }

    override fun onDestroy() {
        userDataListener?.let { listener ->
            userRef?.removeEventListener(listener)
        }

        gemBalanceListener?.let { listener ->
            gemBalanceRef?.removeEventListener(listener)
        }

        super.onDestroy()
    }

    private class StoreAdapter(
        private var items: List<AvatarItem>,
        private var storeType: String,
        private val onItemClick: (AvatarItem) -> Unit
    ) : RecyclerView.Adapter<StoreAdapter.StoreViewHolder>() {

        class StoreViewHolder(itemView: View) :
            RecyclerView.ViewHolder(itemView) {

            val name: TextView =
                itemView.findViewById(R.id.txtAvatarName)

            val image: ImageView =
                itemView.findViewById(R.id.imgAvatar)

            val rewardButton: LinearLayout =
                itemView.findViewById(R.id.btnAvatarReward)

            val rewardImage: ImageView =
                itemView.findViewById(R.id.imgAvatarRewardAd)

            val rewardText: TextView =
                itemView.findViewById(R.id.txtAvatarReward)

            val unlockedLayout: LinearLayout =
                itemView.findViewById(R.id.layoutAvatarUnlocked)
        }

        override fun onCreateViewHolder(
            parent: ViewGroup,
            viewType: Int
        ): StoreViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(
                R.layout.item_store_avatar,
                parent,
                false
            )

            return StoreViewHolder(view)
        }

        override fun onBindViewHolder(
            holder: StoreViewHolder,
            position: Int
        ) {
            val item = items[position]

            holder.name.text = item.name
            holder.image.setImageResource(item.imageRes)
            holder.rewardText.text = item.adProgress

            if (storeType == "gems") {
                // Gems cards always show their own action button.
                holder.unlockedLayout.visibility = View.GONE
                holder.rewardButton.visibility = View.VISIBLE

                val isAdCard = item.name == "5 Gems"

                if (isAdCard) {
                    holder.rewardImage.visibility = View.VISIBLE
                    holder.rewardImage.setImageResource(R.drawable.ads)
                    holder.rewardText.text = "Watch Ad"
                    holder.rewardButton.setBackgroundResource(
                        R.drawable.bg_red_reward
                    )
                    holder.rewardButton.isEnabled = true
                    holder.rewardButton.alpha = 1f
                } else {
                    // Show the price instead of "Watch Ad".
                    holder.rewardImage.visibility = View.GONE
                    holder.rewardText.text = item.adProgress
                    holder.rewardButton.setBackgroundResource(
                        R.drawable.bg_green_button
                    )

                    // Keep clickable so the unavailable message is shown.
                    holder.rewardButton.isEnabled = true
                    holder.rewardButton.alpha = 0.85f
                }
            } else {
                holder.rewardImage.visibility = View.VISIBLE
                holder.rewardButton.setBackgroundResource(
                    R.drawable.bg_red_reward
                )

                val progressCount = item.adProgress
                    .substringBefore("/")
                    .toIntOrNull()

                val progressLimit = item.adProgress
                    .substringAfter("/", "")
                    .toIntOrNull()

                val progressComplete = progressCount != null &&
                        progressLimit != null &&
                        progressLimit > 0 &&
                        progressCount >= progressLimit

                val isUnlocked =
                    item.isUnlockedByDefault || progressComplete

                if (isUnlocked) {
                    holder.rewardButton.visibility = View.GONE
                    holder.unlockedLayout.visibility = View.VISIBLE
                } else {
                    holder.rewardButton.visibility = View.VISIBLE
                    holder.unlockedLayout.visibility = View.GONE
                }
            }

            holder.itemView.setOnClickListener {
                onItemClick(item)
            }

            holder.rewardButton.setOnClickListener {
                onItemClick(item)
            }

            holder.unlockedLayout.setOnClickListener {
                onItemClick(item)
            }
        }

        override fun getItemCount(): Int = items.size

        fun updateItems(
            newItems: List<AvatarItem>,
            newStoreType: String
        ) {
            items = newItems
            storeType = newStoreType
            notifyDataSetChanged()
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
