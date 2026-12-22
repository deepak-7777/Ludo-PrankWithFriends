package com.deepakdk.ludomaster.presentation

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DailyRewardManager {
    private const val REWARD_AMOUNT = 5
    private const val PREFS_GUEST = "store_progress_guest"
    private const val KEY_LAST_CLAIM = "daily_reward_last_claim_date"
    private const val KEY_GEM_BALANCE = "gem_balance"

    data class ClaimResult(
        val success: Boolean,
        val alreadyClaimed: Boolean,
        val newBalance: Int? = null
    )

    private fun todayDate(): String {
        return SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        ).format(Date())
    }

    fun claim(context: Context, callback: (ClaimResult) -> Unit) {

        val today = todayDate()
        val user = FirebaseAuth.getInstance().currentUser

        // Guest user: SharedPreferences
        if (user == null) {

            val prefs = context.getSharedPreferences(
                PREFS_GUEST,
                Context.MODE_PRIVATE
            )

            val lastClaim = prefs.getString(KEY_LAST_CLAIM, "")

            if (lastClaim == today) {
                callback(
                    ClaimResult(
                        success = false,
                        alreadyClaimed = true
                    )
                )
                return
            }

            val currentGems = prefs.getInt(KEY_GEM_BALANCE, 0)
            val newBalance = currentGems + REWARD_AMOUNT

            // Save date and Gems together.
            prefs.edit()
                .putString(KEY_LAST_CLAIM, today)
                .putInt(KEY_GEM_BALANCE, newBalance)
                .commit()

            callback(
                ClaimResult(
                    success = true,
                    alreadyClaimed = false,
                    newBalance = newBalance
                )
            )
            return
        }

        // Signed-in user: Firebase transaction
        val userRef = FirebaseDatabase.getInstance()
            .getReference("users")
            .child(user.uid)

        userRef.runTransaction(object : Transaction.Handler {

            override fun doTransaction(
                currentData: MutableData
            ): Transaction.Result {

                val lastClaim = currentData
                    .child("dailyReward")
                    .child("lastClaimDate")
                    .getValue(String::class.java)

                // Prevent another claim on the same date.
                if (lastClaim == today) {
                    return Transaction.abort()
                }

                val currentGems = currentData
                    .child("gems")
                    .getValue(Int::class.java) ?: 0

                currentData.child("gems").value =
                    currentGems + REWARD_AMOUNT

                currentData
                    .child("dailyReward")
                    .child("lastClaimDate")
                    .value = today

                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                snapshot: DataSnapshot?
            ) {

                if (error != null) {
                    callback(
                        ClaimResult(
                            success = false,
                            alreadyClaimed = false
                        )
                    )
                    return
                }

                if (!committed) {
                    callback(
                        ClaimResult(
                            success = false,
                            alreadyClaimed = true
                        )
                    )
                    return
                }

                val newBalance = snapshot
                    ?.child("gems")
                    ?.getValue(Int::class.java)

                callback(
                    ClaimResult(
                        success = true,
                        alreadyClaimed = false,
                        newBalance = newBalance
                    )
                )
            }
        })
    }

    fun checkClaimStatus(
        context: Context,
        callback: (Boolean) -> Unit
    ) {
        val today = todayDate()
        val user = FirebaseAuth.getInstance().currentUser

        // Guest user
        if (user == null) {
            val prefs = context.getSharedPreferences(
                PREFS_GUEST,
                Context.MODE_PRIVATE
            )

            callback(
                prefs.getString(KEY_LAST_CLAIM, "") == today
            )
            return
        }

        // Signed-in user
        FirebaseDatabase.getInstance()
            .getReference("users")
            .child(user.uid)
            .child("dailyReward")
            .child("lastClaimDate")
            .get()
            .addOnSuccessListener { snapshot ->

                callback(
                    snapshot.getValue(String::class.java) == today
                )
            }
            .addOnFailureListener {
                callback(false)
            }
    }
}
