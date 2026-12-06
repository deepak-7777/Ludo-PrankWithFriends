package com.deepakdk.ludomaster.data

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction

object GameStatsManager {
    private const val GUEST_PREFS = "store_progress_guest"
    private val statFields = listOf(
        "gamesPlayed",
        "gamesWon",
        "gamesLost",
        "firstPlace",
        "secondPlace",
        "thirdPlace"
    )
    fun saveResult(
        context: Context,
        mode: String,
        won: Boolean,
        rank: Int
    ) {
        if (mode !in listOf("2p", "3p", "4p", "teamUp")) return

        val updates = mutableMapOf<String, Any>()

        updates["gamesPlayed"] = 1
        updates["gamesWon"] = if (won) 1 else 0
        updates["gamesLost"] = if (won) 0 else 1
        updates["firstPlace"] = if (rank == 1) 1 else 0
        updates["secondPlace"] = if (rank == 2) 1 else 0
        updates["thirdPlace"] = if (rank == 3) 1 else 0

        val uid = FirebaseAuth.getInstance().currentUser?.uid

        if (uid != null) {
            val statsRef = FirebaseDatabase.getInstance()
                .reference
                .child("users")
                .child(uid)
                .child("gameStats")
                .child(mode)

            statsRef.runTransaction(object : Transaction.Handler {
                override fun doTransaction(
                    currentData: MutableData
                ): Transaction.Result {
                    for (field in statFields) {
                        val oldValue = currentData.child(field)
                            .getValue(Long::class.java) ?: 0L

                        val increment = (updates[field] as? Number)
                            ?.toLong() ?: 0L

                        currentData.child(field).value = oldValue + increment
                    }
                    return Transaction.success(currentData)
                }

                override fun onComplete(
                    error: com.google.firebase.database.DatabaseError?,
                    committed: Boolean,
                    currentData: com.google.firebase.database.DataSnapshot?
                ) {
                    // Firebase transaction completion.
                }
            })
        } else {
            val prefs = context.getSharedPreferences(
                GUEST_PREFS,
                Context.MODE_PRIVATE
            )
            val editor = prefs.edit()

            for (field in statFields) {
                val key = "game_stats_${mode}_${field}"
                val oldValue = prefs.getInt(key, 0)
                val increment = (updates[field] as? Number)?.toInt() ?: 0

                editor.putInt(key, oldValue + increment)
            }
            editor.apply()
        }
    }
}
