package com.deepakdk.ludomaster.game

import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.firebase.database.FirebaseDatabase

object OnlinePrankExpiryManager {
    private const val TAG = "PRANK_EXPIRY"
    private const val CHECK_INTERVAL = 15_000L
    private val handler = Handler(Looper.getMainLooper())
    private val database =
        FirebaseDatabase.getInstance().reference
    private var currentCode = ""
    private var checkRunnable: Runnable? = null

    fun start(joinCode: String) {

        val code = joinCode.trim().uppercase()

        if (code.isBlank()) return

        // Avoid starting the same timer repeatedly.
        if (currentCode == code && checkRunnable != null) {
            return
        }

        stop()

        currentCode = code

        val runnable = object : Runnable {

            override fun run() {

                if (currentCode != code) return

                checkExpiry(code, this)
            }
        }

        checkRunnable = runnable

        // Check immediately.
        handler.post(runnable)
    }

    private fun checkExpiry(
        code: String,
        runnable: Runnable
    ) {

        database
            .child("onlinePrankPresenceExpiry")
            .child(code)
            .get()
            .addOnSuccessListener { snapshot ->

                if (currentCode != code) return@addOnSuccessListener

                if (!snapshot.exists()) {
                    Log.d(TAG, "Expiry record missing: $code")
                    stop()
                    return@addOnSuccessListener
                }

                val expiresAt =
                    snapshot.child("expiresAt")
                        .getValue(Long::class.java) ?: 0L

                if (expiresAt <= 0L) {
                    scheduleNextCheck(code, runnable)
                    return@addOnSuccessListener
                }

                val now = System.currentTimeMillis()

                if (now >= expiresAt) {

                    deleteExpiredPresence(code)

                } else {

                    scheduleNextCheck(code, runnable)
                }
            }
            .addOnFailureListener { error ->

                Log.e(
                    TAG,
                    "Expiry check failed: ${error.message}"
                )

                scheduleNextCheck(code, runnable)
            }
    }

    private fun scheduleNextCheck(
        code: String,
        runnable: Runnable
    ) {

        if (currentCode != code) return

        handler.removeCallbacks(runnable)

        handler.postDelayed(
            runnable,
            CHECK_INTERVAL
        )
    }

    private fun deleteExpiredPresence(code: String) {

        val updates = hashMapOf<String, Any?>(
            "onlinePrankPresence/$code" to null,
            "onlinePrankPresenceExpiry/$code" to null
        )

        database
            .updateChildren(updates)
            .addOnSuccessListener {

                Log.d(
                    TAG,
                    "Expired presence deleted: $code"
                )

                stop()
            }
            .addOnFailureListener { error ->

                Log.e(
                    TAG,
                    "Presence deletion failed: ${error.message}"
                )

                checkRunnable?.let {
                    scheduleNextCheck(code, it)
                }
            }
    }

    fun stop() {

        checkRunnable?.let {
            handler.removeCallbacks(it)
        }
        checkRunnable = null
        currentCode = ""
    }

    fun createExpiry(
        joinCode: String,
        hostUid: String,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val code = joinCode.trim().uppercase()

        val now = System.currentTimeMillis()

        val expiryData = mapOf(
            "hostUid" to hostUid,
            "createdAt" to now,
            "expiresAt" to (now + 45 * 60 * 1000L)    // 45 minutes saved
        )

        FirebaseDatabase.getInstance()
            .getReference("onlinePrankPresenceExpiry")
            .child(code)
            .setValue(expiryData)
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener {
                onError(it)
            }
    }

}
