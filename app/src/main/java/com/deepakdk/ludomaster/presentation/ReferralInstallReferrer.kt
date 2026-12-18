package com.deepakdk.ludomaster.presentation

import android.content.Context
import android.net.Uri
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import com.android.installreferrer.api.InstallReferrerClient.InstallReferrerResponse
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction

object ReferralInstallReferrer {
    private const val PREFS_NAME = "referral_install_prefs"
    private const val KEY_PENDING_INVITER = "pending_inviter_uid"
    private const val KEY_REFERRER_CHECKED = "referrer_checked"

    // Capture referral information from Google Play only once.
    fun capture(context: Context) {

        val appContext = context.applicationContext

        val prefs = appContext.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )

        // Do not capture again after a successful Play response.
        if (prefs.getBoolean(KEY_REFERRER_CHECKED, false)) {
            return
        }

        // Do not overwrite an already captured referral.
        if (!prefs.getString(KEY_PENDING_INVITER, null).isNullOrBlank()) {
            return
        }

        val client = InstallReferrerClient.newBuilder(appContext).build()

        client.startConnection(object : InstallReferrerStateListener {

            override fun onInstallReferrerSetupFinished(responseCode: Int) {

                try {
                    if (responseCode == InstallReferrerResponse.OK) {

                        val referrer = client.installReferrer.installReferrer

                        val inviterUid = Uri.parse(
                            "https://example.com/?$referrer"
                        ).getQueryParameter("inviterUid")

                        if (!inviterUid.isNullOrBlank()) {
                            prefs.edit()
                                .putString(KEY_PENDING_INVITER, inviterUid)
                                .putBoolean(KEY_REFERRER_CHECKED, true)
                                .apply()
                        } else {
                            // Play response received, but no referral exists.
                            prefs.edit()
                                .putBoolean(KEY_REFERRER_CHECKED, true)
                                .apply()
                        }
                    }

                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    client.endConnection()
                }
            }

            override fun onInstallReferrerServiceDisconnected() {
                client.endConnection()
            }
        })
    }

    // Get captured inviter UID.
    fun getPendingInviterUid(context: Context): String? {

        return context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).getString(KEY_PENDING_INVITER, null)
    }

    // Clear captured inviter UID after successful attachment.
    fun clearPendingInviterUid(context: Context) {

        context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).edit()
            .remove(KEY_PENDING_INVITER)
            .apply()
    }

    // Attach referral to the newly signed-in user.
    fun attachPendingReferral(
        context: Context,
        inviteeUid: String,
        onComplete: (Boolean) -> Unit
    ) {

        val inviterUid = getPendingInviterUid(context)

        if (inviterUid.isNullOrBlank()) {
            onComplete(false)
            return
        }

        // Self-referral allowed nahi hai.
        if (inviterUid == inviteeUid) {
            clearPendingInviterUid(context)
            onComplete(false)
            return
        }

        val referralRef = FirebaseDatabase.getInstance()
            .getReference("users")
            .child(inviteeUid)
            .child("referral")

        referralRef.runTransaction(object : Transaction.Handler {

            override fun doTransaction(
                currentData: MutableData
            ): Transaction.Result {

                // Existing referral ko overwrite nahi karna.
                if (currentData.child("inviterUid").value != null) {
                    return Transaction.abort()
                }

                currentData.child("inviterUid").value = inviterUid
                currentData.child("attachedAt").value = ServerValue.TIMESTAMP

                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?
            ) {

                val existingInviterUid = currentData
                    ?.child("inviterUid")
                    ?.getValue(String::class.java)

                // Only accept the same inviter, not another existing inviter.
                val success = error == null &&
                        (committed || existingInviterUid == inviterUid)

                if (success) {
                    clearPendingInviterUid(context)
                }

                onComplete(success)
            }
        })
    }
}
