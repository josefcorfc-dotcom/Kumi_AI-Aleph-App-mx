package com.example.security

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

data class AppCheckStatus(
    val firebaseInitialized: Boolean,
    val providerMode: String,
    val debugTokenProvided: Boolean,
    val lastError: String? = null
)

object AppCheckRegistry {
    @Volatile
    var status: AppCheckStatus = AppCheckStatus(
        firebaseInitialized = false,
        providerMode = "PENDING",
        debugTokenProvided = false
    )
        internal set
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val apps = FirebaseApp.getApps(context)
        val app = if (apps.isEmpty()) {
            FirebaseApp.initializeApp(context)
        } else {
            FirebaseApp.getInstance()
        }

        if (app == null) {
            Log.w(TAG, "FirebaseApp default options not present; App Check provider deferred until Firebase provisioning.")
            AppCheckRegistry.status = AppCheckStatus(
                firebaseInitialized = false,
                providerMode = if (BuildConfig.DEBUG) "DEBUG_PENDING_PROVISION" else "RELEASE_PENDING_PROVISION",
                debugTokenProvided = !intent?.getStringExtra(DEBUG_TOKEN_EXTRA).isNullOrEmpty(),
                lastError = "FirebaseApp not initialized (google-services.json required)."
            )
            return
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = app.persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() ensures the secret is written before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            AppCheckRegistry.status = AppCheckStatus(
                firebaseInitialized = true,
                providerMode = "DEBUG_APP_CHECK",
                debugTokenProvided = !debugToken.isNullOrEmpty()
            )
        } else {
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                    AppCheckRegistry.status = AppCheckStatus(
                        firebaseInitialized = true,
                        providerMode = "RECAPTCHA_ENTERPRISE",
                        debugTokenProvided = false
                    )
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                    AppCheckRegistry.status = AppCheckStatus(
                        firebaseInitialized = true,
                        providerMode = "RECAPTCHA_MISSING_KEY",
                        debugTokenProvided = false,
                        lastError = "recaptcha_site_key resource string is blank."
                    )
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
                AppCheckRegistry.status = AppCheckStatus(
                    firebaseInitialized = true,
                    providerMode = "RECAPTCHA_MISSING_RESOURCE",
                    debugTokenProvided = false,
                    lastError = "recaptcha_site_key string resource not found."
                )
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        AppCheckRegistry.status = AppCheckStatus(
            firebaseInitialized = false,
            providerMode = "ERROR",
            debugTokenProvided = false,
            lastError = e.localizedMessage ?: "App Check initialization error"
        )
    }
}
