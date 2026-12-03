package com.example.api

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
private const val TOKEN_STORE_PREFIX = "com.google.firebase.appcheck.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

object AppCheckDiagnostics {
    @Volatile var isDebugBuild: Boolean = BuildConfig.DEBUG
    @Volatile var hasIntentDebugToken: Boolean = false
    @Volatile var hasPersistedDebugSecret: Boolean = false
    @Volatile var providerInstalled: String = "Uninitialized"
    @Volatile var initError: String? = null

    fun summary(): String = buildString {
        append("debug=$isDebugBuild")
        append(", intentToken=$hasIntentDebugToken")
        append(", persistedSecret=$hasPersistedDebugSecret")
        append(", provider=$providerInstalled")
        initError?.let { append(", initError=$it") }
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val firebaseApp = FirebaseApp.getInstance()
        val persistenceKey = firebaseApp.persistenceKey
        AppCheckDiagnostics.isDebugBuild = BuildConfig.DEBUG
        AppCheckDiagnostics.initError = null

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
            val debugPrefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val previousSecret = debugPrefs.getString(DEBUG_SECRET_KEY, null)

            if (!debugToken.isNullOrEmpty()) {
                AppCheckDiagnostics.hasIntentDebugToken = true
                // Synchronous commit() ensures the debug secret is persisted before provider initialization.
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                if (previousSecret != debugToken) {
                    // Clear any stale cached App Check token minted under a prior debug secret.
                    context.getSharedPreferences(
                        "$TOKEN_STORE_PREFIX$persistenceKey",
                        Context.MODE_PRIVATE
                    ).edit()
                        .clear()
                        .commit()
                }
                AppCheckDiagnostics.hasPersistedDebugSecret = true
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                AppCheckDiagnostics.hasIntentDebugToken = false
                if (previousSecret.isNullOrEmpty()) {
                    // On a physical device launched without an intent extra, persist a stable UUID synchronously.
                    val generatedSecret = java.util.UUID.randomUUID().toString()
                    debugPrefs.edit()
                        .putString(DEBUG_SECRET_KEY, generatedSecret)
                        .commit()
                    AppCheckDiagnostics.hasPersistedDebugSecret = true
                    Log.d(TAG, "Generated and persisted local App Check debug secret.")
                } else {
                    AppCheckDiagnostics.hasPersistedDebugSecret = true
                    Log.w(TAG, "No debug token found in Intent extra; reusing persisted debug secret.")
                }
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            AppCheckDiagnostics.providerInstalled = "Debug"
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance()
                    )
                    AppCheckDiagnostics.providerInstalled = "Recaptcha"
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    AppCheckDiagnostics.providerInstalled = "None"
                    AppCheckDiagnostics.initError = "recaptcha_site_key is blank"
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                AppCheckDiagnostics.providerInstalled = "None"
                AppCheckDiagnostics.initError = "recaptcha_site_key resource not found"
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        AppCheckDiagnostics.initError = e.localizedMessage ?: e.javaClass.simpleName
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

fun getDebugAppCheckSecret(context: Context): String? {
    if (!BuildConfig.DEBUG) return null
    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val debugPrefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        debugPrefs.getString(DEBUG_SECRET_KEY, null)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to read debug secret", e)
        null
    }
}
