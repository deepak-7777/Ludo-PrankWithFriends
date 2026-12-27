package com.deepakdk.ludomaster.data

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction

object PlayerProgressManager {
    private const val GUEST_PREFS = "store_progress_guest"
    private const val XP_PER_LEVEL = 100
    fun xpForRank(rank: Int): Int {
        return when (rank) {
            1 -> 50
            2 -> 30
            3 -> 20
            else -> 10
        }
    }

    fun addXp(context: Context, earnedXp: Int) {
        if (earnedXp <= 0) return

        val uid = FirebaseAuth.getInstance().currentUser?.uid

        if (uid != null) {
            val progressRef = FirebaseDatabase.getInstance()
                .reference
                .child("users")
                .child(uid)
                .child("playerProgress")

            progressRef.runTransaction(object : Transaction.Handler {
                override fun doTransaction(
                    currentData: MutableData
                ): Transaction.Result {

                    val oldTotalXp = currentData.child("totalXP")
                        .getValue(Long::class.java)?.toInt()
                        ?: currentData.child("totalXP")
                            .getValue(Int::class.java)
                        ?: 0

                    val totalXp = oldTotalXp + earnedXp
                    val level = (totalXp / XP_PER_LEVEL) + 1
                    val xpInLevel = totalXp % XP_PER_LEVEL

                    currentData.child("totalXP").value = totalXp
                    currentData.child("level").value = level
                    currentData.child("xpInLevel").value = xpInLevel
                    currentData.child("xpToNextLevel").value = XP_PER_LEVEL

                    return Transaction.success(currentData)
                }

                override fun onComplete(
                    error: com.google.firebase.database.DatabaseError?,
                    committed: Boolean,
                    currentData: com.google.firebase.database.DataSnapshot?
                ) {
                    // Firebase progress transaction completed.
                }
            })
        } else {
            val prefs = context.getSharedPreferences(
                GUEST_PREFS,
                Context.MODE_PRIVATE
            )

            val oldTotalXp = prefs.getInt("player_total_xp", 0)
            val totalXp = oldTotalXp + earnedXp
            val level = (totalXp / XP_PER_LEVEL) + 1
            val xpInLevel = totalXp % XP_PER_LEVEL

            prefs.edit()
                .putInt("player_total_xp", totalXp)
                .putInt("player_level", level)
                .putInt("player_xp_in_level", xpInLevel)
                .putInt("player_xp_to_next_level", XP_PER_LEVEL)
                .apply()
        }
    }
}
