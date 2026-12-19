package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.example.data.redactSecrets
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

/**
 * Secret-free snapshot of Firebase App Check initialization state for diagnostics UI.
 * Never holds or exposes the raw debug token or reCAPTCHA secret value.
 */
data class AppCheckRuntimeInfo(
    val providerMode: String = "UNINITIALIZED",
    val debugTokenExtraPresent: Boolean = false,
    val persistedDebugSecretPresent: Boolean = false,
    val recaptchaKeyPresent: Boolean = false,
    val installed: Boolean = false,
    val initError: String? = null
)

object AppCheckDiagnostics {
    @Volatile
    var info: AppCheckRuntimeInfo = AppCheckRuntimeInfo()
        internal set
}

fun configureAppCheck(context: Context, intent: Intent?) {
    var debugTokenExtraPresent = false
    var persistedDebugSecretPresent = false
    var recaptchaKeyPresent = false
    var providerMode = if (BuildConfig.DEBUG) "DEBUG" else "RECAPTCHA"
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            debugTokenExtraPresent = !debugToken.isNullOrEmpty()
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            if (debugTokenExtraPresent) {
                // Must use synchronous commit() so DebugAppCheckProviderFactory reads it immediately.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                persistedDebugSecretPresent = true
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                persistedDebugSecretPresent = !prefs.getString(DEBUG_SECRET_KEY, null).isNullOrBlank()
                Log.w(TAG, "No debug token found in Intent extra (persisted=$persistedDebugSecretPresent).")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            AppCheckDiagnostics.info = AppCheckRuntimeInfo(
                providerMode = providerMode,
                debugTokenExtraPresent = debugTokenExtraPresent,
                persistedDebugSecretPresent = persistedDebugSecretPresent,
                recaptchaKeyPresent = false,
                installed = true,
                initError = null
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val resId = context.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                context.packageName
            )
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    recaptchaKeyPresent = true
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    AppCheckDiagnostics.info = AppCheckRuntimeInfo(
                        providerMode = providerMode,
                        debugTokenExtraPresent = false,
                        persistedDebugSecretPresent = false,
                        recaptchaKeyPresent = true,
                        installed = true,
                        initError = null
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    val err = "recaptcha_site_key resource string is blank."
                    Log.e(TAG, err)
                    AppCheckDiagnostics.info = AppCheckRuntimeInfo(
                        providerMode = providerMode,
                        recaptchaKeyPresent = false,
                        installed = false,
                        initError = err
                    )
                }
            } else {
                val err = "recaptcha_site_key string resource not found in package."
                Log.e(TAG, err)
                AppCheckDiagnostics.info = AppCheckRuntimeInfo(
                    providerMode = providerMode,
                    recaptchaKeyPresent = false,
                    installed = false,
                    initError = err
                )
            }
        }
    } catch (e: Exception) {
        val safeMsg = redactSecrets("${e::class.java.simpleName}: ${e.message.orEmpty()}").take(180)
        if (BuildConfig.DEBUG) {
            Log.e(TAG, "Failed to initialize Firebase App Check", e)
        } else {
            Log.e(TAG, "Failed to initialize Firebase App Check: $safeMsg")
        }
        AppCheckDiagnostics.info = AppCheckRuntimeInfo(
            providerMode = providerMode,
            debugTokenExtraPresent = debugTokenExtraPresent,
            persistedDebugSecretPresent = persistedDebugSecretPresent,
            recaptchaKeyPresent = recaptchaKeyPresent,
            installed = false,
            initError = safeMsg
        )
    }
}
