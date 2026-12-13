package com.deepakdk.ludomaster.presentation

import android.animation.Animator
import android.animation.ValueAnimator
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.ProgressBar
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.deepakdk.ludomaster.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class SplashActivity : AppCompatActivity() {

    private lateinit var progressBar: ProgressBar

    private val handler = Handler(Looper.getMainLooper())

    private var progressAnimator: ValueAnimator? = null
    private var hasNavigated = false
    private var firebaseReady = false
    private var animationFinished = false

    private var currentProgress = 0

    private val timeoutRunnable = Runnable {
        // Firebase response na aaye to bhi app open ho jayegi.
        firebaseReady = true
        completeLoadingIfReady()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_splash)

        // Capture referral information from Google Play.
        ReferralInstallReferrer.capture(this)

        progressBar = findViewById(R.id.splashProgress)
        progressBar.max = 100
        progressBar.progress = 0

        checkFirebaseReadiness()
        setupTransparentStatusBar()
    }

    private fun checkFirebaseReadiness() {

        val currentUser = FirebaseAuth.getInstance().currentUser

        // Guest user: Firebase ka wait nahi karna.
        if (currentUser == null) {
            firebaseReady = true
            startGuestLoadingAnimation()
            return
        }

        // Signed-in user: users/{uid} data load hone ka wait.
        startSignedInLoadingAnimation()

        // Maximum 3.5 seconds wait.
        handler.postDelayed(timeoutRunnable, 3500L)

        FirebaseDatabase.getInstance()
            .getReference("users")
            .child(currentUser.uid)
            .get()
            .addOnCompleteListener { task ->

                handler.removeCallbacks(timeoutRunnable)

                if (isFinishing || isDestroyed || hasNavigated) {
                    return@addOnCompleteListener
                }

                // Success ya failure, dono cases mein loading continue hogi.
                firebaseReady = true
                completeLoadingIfReady()
            }
    }

    private fun startGuestLoadingAnimation() {

        progressAnimator?.cancel()

        progressAnimator = ValueAnimator.ofInt(0, 100).apply {

            duration = 700L
            interpolator = DecelerateInterpolator()

            addUpdateListener {
                currentProgress = it.animatedValue as Int
                progressBar.progress = currentProgress
            }

            addListener(object : Animator.AnimatorListener {

                override fun onAnimationStart(animation: Animator) {}

                override fun onAnimationEnd(animation: Animator) {
                    animationFinished = true
                    completeLoadingIfReady()
                }

                override fun onAnimationCancel(animation: Animator) {}

                override fun onAnimationRepeat(animation: Animator) {}
            })

            start()
        }
    }

    private fun startSignedInLoadingAnimation() {

        progressAnimator?.cancel()

        progressAnimator = ValueAnimator.ofInt(0, 90).apply {

            duration = 2000L
            interpolator = DecelerateInterpolator()

            addUpdateListener {
                currentProgress = it.animatedValue as Int
                progressBar.progress = currentProgress
            }

            addListener(object : Animator.AnimatorListener {

                override fun onAnimationStart(animation: Animator) {}

                override fun onAnimationEnd(animation: Animator) {
                    // Firebase ready hone tak progress 90% par rukegi.
                    currentProgress = 90
                    progressBar.progress = 90
                    animationFinished = true
                    completeLoadingIfReady()
                }

                override fun onAnimationCancel(animation: Animator) {}

                override fun onAnimationRepeat(animation: Animator) {}
            })

            start()
        }
    }

    private fun completeLoadingIfReady() {

        if (hasNavigated || !firebaseReady) return

        // Guest ke liye bhi animation complete honi chahiye.
        if (!animationFinished) return

        progressAnimator?.cancel()

        progressAnimator = ValueAnimator.ofInt(
            progressBar.progress,
            100
        ).apply {

            duration = 350L
            interpolator = DecelerateInterpolator()

            addUpdateListener {
                progressBar.progress = it.animatedValue as Int
            }

            addListener(object : Animator.AnimatorListener {

                override fun onAnimationStart(animation: Animator) {}

                override fun onAnimationEnd(animation: Animator) {
                    openMainActivity()
                }

                override fun onAnimationCancel(animation: Animator) {}

                override fun onAnimationRepeat(animation: Animator) {}
            })

            start()
        }
    }

    private fun openMainActivity() {

        if (hasNavigated || isFinishing || isDestroyed) return

        hasNavigated = true
        handler.removeCallbacks(timeoutRunnable)

        val intent = Intent(this, MainActivity::class.java)
        startActivity(intent)

        finish()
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

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        progressAnimator?.cancel()
        progressAnimator = null
        super.onDestroy()
    }
}
