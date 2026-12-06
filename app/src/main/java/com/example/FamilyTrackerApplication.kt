package com.example

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

class FamilyTrackerApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        setupFirebaseAppCheck()
    }

    private fun setupFirebaseAppCheck() {
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }

            val firebaseAppCheck = FirebaseAppCheck.getInstance()

            if (BuildConfig.DEBUG) {
                // In Debug mode and local testing/emulators, use the Debug provider factory
                firebaseAppCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.i(TAG, "Firebase App Check initialized with DebugAppCheckProviderFactory")
            } else {
                // In Production, use Google Play Integrity provider to attest app and device authenticity
                firebaseAppCheck.installAppCheckProviderFactory(
                    PlayIntegrityAppCheckProviderFactory.getInstance()
                )
                Log.i(TAG, "Firebase App Check initialized with PlayIntegrityAppCheckProviderFactory")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Notice: Firebase App Check setup fallback: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "FamilyTrackerApp"
    }
}
