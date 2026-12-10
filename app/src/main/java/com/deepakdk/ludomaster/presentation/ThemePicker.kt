package com.deepakdk.ludomaster.presentation

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deepakdk.ludomaster.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class ThemePicker(
    private val activity: Activity,
    private val onBoardSelected: ((Int) -> Unit)? = null
) {

    data class ThemeItem(
        val name: String,
        val imageRes: Int,
        val isDefaultUnlocked: Boolean = false
    )

    private val prefs = activity.getSharedPreferences(
        "ludo_theme_settings",
        Context.MODE_PRIVATE
    )

    private val database = FirebaseDatabase.getInstance().reference

    private val userId: String?
        get() = FirebaseAuth.getInstance().currentUser?.uid

    private val boards = listOf(
        ThemeItem("Classic Board", R.drawable.board_players, true),
        ThemeItem("Pastel Board", R.drawable.board_3),
        ThemeItem("Emerald Jade", R.drawable.board_8_emerald_jade),
        ThemeItem("Neon Night", R.drawable.board_2)
    )

    private val diceThemes = listOf(
        ThemeItem("Classic Dice", R.drawable.dice_1_classic_ivory, true),
        ThemeItem("Ruby Red", R.drawable.dice_2_ruby_red),
        ThemeItem("Royal Gold", R.drawable.dice_4_royal_gold),
        ThemeItem("Mandala Teal", R.drawable.dice_5_mandala_teal),
        ThemeItem("Neon Midnight", R.drawable.dice_3_neon_midnight),
        ThemeItem("Emerald Jade", R.drawable.dice_6_emerald_jade)
    )

    fun showBoards() {
        showPicker(
            title = "Choose Board",
            type = "board",
            preferenceKey = "selected_board",
            databaseKey = "selectedBoard",
            defaultName = "Classic Board",
            items = boards
        )
    }

    fun showDice() {
        showPicker(
            title = "Choose Dice",
            type = "dice",
            preferenceKey = "selected_dice",
            databaseKey = "selectedDice",
            defaultName = "Classic Dice",
            items = diceThemes
        )
    }

    private fun themeKey(type: String, item: ThemeItem): String {
        val cleanName = item.name.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')

        return "unlocked_${type}_$cleanName"
    }

    private fun storeItemKey(type: String, item: ThemeItem): String {
        return "${type}_${item.name.lowercase()}"
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
    }

    private fun isThemeUnlocked(
        type: String,
        item: ThemeItem
    ): Boolean {
        if (item.isDefaultUnlocked) return true

        return prefs.getBoolean(
            themeKey(type, item),
            false
        )
    }

    private fun getSelectedName(
        preferenceKey: String,
        defaultName: String
    ): String {
        return prefs.getString(preferenceKey, defaultName)
            ?: defaultName
    }

    fun getSelectedBoardResId(): Int {
        val selectedName = getSelectedName(
            preferenceKey = "selected_board",
            defaultName = "Classic Board"
        )

        return boards.firstOrNull { it.name == selectedName }?.imageRes
            ?: R.drawable.board_players
    }

    fun getBoardIdFromResId(resId: Int): String {
        return boards.firstOrNull { it.imageRes == resId }
            ?.let { activity.resources.getResourceEntryName(it.imageRes) }
            ?: "board_players"
    }

    private fun showPicker(
        title: String,
        type: String,
        preferenceKey: String,
        databaseKey: String,
        defaultName: String,
        items: List<ThemeItem>
    ) {
        if (items.isEmpty() || activity.isFinishing || activity.isDestroyed) {
            return
        }

        val dialog = Dialog(activity)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = roundedBackground(
                Color.rgb(24, 29, 48),
                20
            )
        }

        val titleView = TextView(activity).apply {
            text = title
            textSize = 22f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        val recyclerView = RecyclerView(activity).apply {
            layoutManager = GridLayoutManager(activity, 2)
            isNestedScrollingEnabled = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val closeButton = Button(activity).apply {
            text = "CLOSE"
            textSize = 14f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = true
            gravity = Gravity.CENTER
            elevation = dp(4).toFloat()

            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.rgb(255, 165, 0),
                    Color.rgb(255, 110, 0)
                )
            ).apply {
                cornerRadius = dp(14).toFloat()
            }

            setPadding(dp(20), dp(12), dp(20), dp(12))
            minHeight = dp(48)
            stateListAnimator = null

            setOnClickListener {
                animate()
                    .scaleX(0.95f)
                    .scaleY(0.95f)
                    .setDuration(80)
                    .withEndAction {
                        dialog.dismiss()
                    }
                    .start()
            }
        }

        root.addView(
            titleView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
        )

        root.addView(
            recyclerView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        root.addView(
            closeButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        )

        dialog.setContentView(root)
        dialog.setCancelable(true)
        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        val selectedName = getSelectedName(
            preferenceKey,
            defaultName
        )

        // Store ke Firebase se milne wali unlocked themes.
        val storeUnlockedKeys = mutableSetOf<String>()

        // Local aur Firebase unlock status dono ka combined check.
        val isAvailable: (ThemeItem) -> Boolean = { item ->
            isThemeUnlocked(type, item) ||
                    storeUnlockedKeys.contains(storeItemKey(type, item))
        }

        val adapter = ThemeAdapter(
            items = items,
            type = type,
            selectedName = selectedName,
            isUnlocked = { item ->
                isAvailable(item)
            },
            onSelect = { item ->
                if (!isAvailable(item)) {
                    showCustomToast(
                        "Please unlock this item from Store first!",
                        item.imageRes
                    )
                } else {
                    saveTheme(
                        item = item,
                        preferenceKey = preferenceKey,
                        databaseKey = databaseKey,
                        onSaved = {
                            if (!activity.isFinishing && !activity.isDestroyed) {
                                if (type == "board") {
                                    onBoardSelected?.invoke(item.imageRes)
                                }

                                showCustomToast(
                                    "${item.name} saved!",
                                    item.imageRes
                                )
                                dialog.dismiss()
                            }
                        },
                        onFirebaseError = {
                            if (!activity.isFinishing &&
                                !activity.isDestroyed
                            ) {
                                showCustomToast(
                                    "Theme save failed. Please try again.",
                                    item.imageRes
                                )
                            }
                        }
                    )
                }
            }
        )

        recyclerView.adapter = adapter

        dialog.show()

        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        dialog.window?.setLayout(
            (activity.resources.displayMetrics.widthPixels * 0.92f).toInt(),
            (activity.resources.displayMetrics.heightPixels * 0.78f).toInt()
        )

        // Dialog show hone ke baad Store unlock/purchase status load karo.
        loadStoreUnlocks(type, items) { unlockedKeys ->
            if (!activity.isFinishing &&
                !activity.isDestroyed &&
                dialog.isShowing
            ) {
                storeUnlockedKeys.clear()
                storeUnlockedKeys.addAll(unlockedKeys)
                adapter.notifyDataSetChanged()
            }
        }
    }

    private fun loadStoreUnlocks(
        type: String,
        items: List<ThemeItem>,
        onLoaded: (Set<String>) -> Unit
    ) {
        val uid = userId

        // Guest user ke liye Firebase account unlock data nahi hai.
        if (uid == null) {
            onLoaded(emptySet())
            return
        }

        database.child("users")
            .child(uid)
            .child("store")
            .addListenerForSingleValueEvent(
                object : ValueEventListener {

                    override fun onDataChange(snapshot: DataSnapshot) {
                        val unlockedKeys = mutableSetOf<String>()

                        val unlockedSnapshot =
                            snapshot.child("unlocked")

                        val purchasedSnapshot =
                            snapshot.child("purchased")

                        items.forEach { item ->
                            val key = storeItemKey(type, item)

                            val unlocked =
                                unlockedSnapshot.child(key)
                                    .getValue(Boolean::class.java) == true

                            val purchased =
                                purchasedSnapshot.child(key)
                                    .getValue(Boolean::class.java) == true

                            if (unlocked || purchased) {
                                unlockedKeys.add(key)
                            }
                        }

                        onLoaded(unlockedKeys)
                    }

                    override fun onCancelled(error: DatabaseError) {
                        // Local unlock preferences phir bhi kaam karengi.
                        onLoaded(emptySet())
                    }
                }
            )
    }

    private fun showCustomToast(
        message: String,
        imageRes: Int
    ) {
        val inflater = LayoutInflater.from(activity)

        val layout = inflater.inflate(
            R.layout.item_toast_setting_theme,
            activity.findViewById(android.R.id.content),
            false
        )

        val toastMessage = layout.findViewById<TextView>(
            R.id.toastMessage
        )

        val toastIcon = layout.findViewById<ImageView>(
            R.id.toastIcon
        )

        toastMessage.text = message
        toastIcon.setImageResource(imageRes)

        @Suppress("DEPRECATION")
        Toast(activity).apply {
            duration = Toast.LENGTH_SHORT
            view = layout
            setGravity(
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
                0,
                dp(120)
            )
        }.show()
    }

    private fun saveTheme(
        item: ThemeItem,
        preferenceKey: String,
        databaseKey: String,
        onSaved: () -> Unit,
        onFirebaseError: () -> Unit
    ) {
        val uid = userId

        // Guest user: selection local device par save hogi.
        if (uid == null) {
            prefs.edit()
                .putString(preferenceKey, item.name)
                .apply()

            onSaved()
            return
        }

        val drawableName = activity.resources.getResourceEntryName(
            item.imageRes
        )

        val themeData = mapOf(
            "name" to item.name,
            "drawableName" to drawableName
        )

        // Signed-in user ke liye pehle Firebase save successful ho.
        database.child("users")
            .child(uid)
            .child("themeSettings")
            .child(databaseKey)
            .setValue(themeData)
            .addOnSuccessListener {
                prefs.edit()
                    .putString(preferenceKey, item.name)
                    .apply()

                onSaved()
            }
            .addOnFailureListener {
                onFirebaseError()
            }
    }

    private fun dp(value: Int): Int {
        return (
                value * activity.resources.displayMetrics.density
                ).toInt()
    }

    private fun roundedBackground(
        color: Int,
        radiusDp: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
        }
    }

    private inner class ThemeAdapter(
        private val items: List<ThemeItem>,
        private val type: String,
        private val selectedName: String,
        private val isUnlocked: (ThemeItem) -> Boolean,
        private val onSelect: (ThemeItem) -> Unit
    ) : RecyclerView.Adapter<ThemeAdapter.ThemeViewHolder>() {

        inner class ThemeViewHolder(view: View) :
            RecyclerView.ViewHolder(view) {

            val card: LinearLayout =
                view.findViewById(R.id.themeCard)

            val preview: ImageView =
                view.findViewById(R.id.imgThemePreview)

            val name: TextView =
                view.findViewById(R.id.txtThemeName)

            val selected: TextView =
                view.findViewById(R.id.txtThemeSelected)

            val lock: TextView =
                view.findViewById(R.id.imgThemeLock)
        }

        override fun onCreateViewHolder(
            parent: ViewGroup,
            viewType: Int
        ): ThemeViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(
                    R.layout.item_theme_card,
                    parent,
                    false
                )

            return ThemeViewHolder(view)
        }

        override fun onBindViewHolder(
            holder: ThemeViewHolder,
            position: Int
        ) {
            val item = items[position]
            val unlocked = isUnlocked(item)
            val isSelected = item.name == selectedName

            holder.preview.setImageResource(item.imageRes)
            holder.name.text = item.name

            holder.selected.text =
                if (isSelected) "SELECTED" else ""

            holder.selected.visibility =
                if (isSelected) View.VISIBLE else View.GONE

            holder.lock.visibility =
                if (unlocked) View.GONE else View.VISIBLE

            holder.preview.alpha =
                if (unlocked) 1f else 0.4f

            holder.card.alpha =
                if (unlocked) 1f else 0.85f

            holder.card.setOnClickListener {
                onSelect(item)
            }
        }

        override fun getItemCount(): Int = items.size
    }


}