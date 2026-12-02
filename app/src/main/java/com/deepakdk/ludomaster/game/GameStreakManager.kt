package com.deepakdk.ludomaster.game

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object GameStreakManager {
    private const val PREFS_NAME = "store_progress_guest"
    private const val STREAK_KEY = "game_streak_current"
    private const val LAST_DATE_KEY = "game_streak_last_played_date"

    private const val TAG = "GAME_STREAK"

    private fun getTodayDate(): String {
        return SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        ).format(Date())
    }

    private fun getYesterdayDate(): String {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DATE, -1)

        return SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        ).format(calendar.time)
    }

    fun onGameCompleted(context: Context) {
        val user = FirebaseAuth.getInstance().currentUser

        // Guest user: save streak locally.
        if (user == null) {
            updateGuestStreak(context)
            return
        }

        // Signed-in user: save streak in Firebase.
        updateFirebaseStreak(user.uid)
    }

    private fun updateGuestStreak(context: Context) {
        val prefs = context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )

        synchronized(GameStreakManager::class.java) {
            val today = getTodayDate()
            val yesterday = getYesterdayDate()

            val currentStreak = prefs.getInt(
                STREAK_KEY,
                0
            )

            val lastPlayedDate = prefs.getString(
                LAST_DATE_KEY,
                null
            )

            // Same day: streak already counted.
            if (lastPlayedDate == today) {
                Log.d(TAG, "Guest streak already counted today")
                return
            }

            val newStreak = when (lastPlayedDate) {
                yesterday -> currentStreak + 1
                else -> 1
            }

            prefs.edit()
                .putInt(STREAK_KEY, newStreak)
                .putString(LAST_DATE_KEY, today)
                .apply()

            Log.d(
                TAG,
                "Guest streak updated: $newStreak"
            )
        }
    }

    private fun updateFirebaseStreak(uid: String) {
        val streakRef = FirebaseDatabase.getInstance()
            .getReference("users")
            .child(uid)
            .child("gameStreak")

        val today = getTodayDate()
        val yesterday = getYesterdayDate()

        streakRef.runTransaction(
            object : Transaction.Handler {

                override fun doTransaction(
                    currentData: MutableData
                ): Transaction.Result {

                    val currentStreak =
                        currentData.child("currentStreak")
                            .value
                            ?.toString()
                            ?.toIntOrNull()
                            ?: 0

                    val lastPlayedDate =
                        currentData.child("lastPlayedDate")
                            .value as? String

                    // Already counted today.
                    if (lastPlayedDate == today) {
                        return Transaction.success(currentData)
                    }

                    val newStreak = when (lastPlayedDate) {
                        yesterday -> currentStreak + 1
                        else -> 1
                    }

                    currentData.child("currentStreak").value =
                        newStreak

                    currentData.child("lastPlayedDate").value =
                        today

                    return Transaction.success(currentData)
                }

                override fun onComplete(
                    error: DatabaseError?,
                    committed: Boolean,
                    currentData: DataSnapshot?
                ) {
                    if (error != null) {
                        Log.e(
                            TAG,
                            "Firebase streak update failed",
                            error.toException()
                        )
                        return
                    }

                    if (committed) {
                        Log.d(
                            TAG,
                            "Firebase streak updated: ${
                                currentData?.child("currentStreak")?.value
                            }"
                        )
                    }
                }
            }
        )
    }
}
