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
    val buildConfigTokenPresent: Boolean = false,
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
    var buildConfigTokenPresent = false
    var recaptchaKeyPresent = false
    val providerMode = if (BuildConfig.DEBUG) "DEBUG" else "RECAPTCHA"
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            val intentToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            debugTokenExtraPresent = !intentToken.isNullOrEmpty()

            val buildConfigToken = try {
                val field = BuildConfig::class.java.getField("APPCHECK_DEBUG_TOKEN")
                field.get(null) as? String
            } catch (_: Exception) {
                ""
            }
            buildConfigTokenPresent = !buildConfigToken.isNullOrBlank()

            val activeToken = when {
                !intentToken.isNullOrBlank() -> intentToken
                !buildConfigToken.isNullOrBlank() -> buildConfigToken
                else -> null
            }

            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )

            if (!activeToken.isNullOrBlank()) {
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, activeToken)
                    .commit()
                persistedDebugSecretPresent = true
                Log.d(TAG, "App Check debug secret successfully set from override source.")
            } else {
                persistedDebugSecretPresent = !prefs.getString(DEBUG_SECRET_KEY, null).isNullOrBlank()
                Log.w(TAG, "No override debug token found (persisted=$persistedDebugSecretPresent).")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            AppCheckDiagnostics.info = AppCheckRuntimeInfo(
                providerMode = providerMode,
                debugTokenExtraPresent = debugTokenExtraPresent,
                persistedDebugSecretPresent = persistedDebugSecretPresent,
                buildConfigTokenPresent = buildConfigTokenPresent,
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
                        buildConfigTokenPresent = false,
                        recaptchaKeyPresent = true,
                        installed = true,
                        initError = null
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    installPlayIntegrityFallback(providerMode)
                }
            } else {
                installPlayIntegrityFallback(providerMode)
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
            buildConfigTokenPresent = buildConfigTokenPresent,
            recaptchaKeyPresent = recaptchaKeyPresent,
            installed = false,
            initError = safeMsg
        )
    }
}

private fun installPlayIntegrityFallback(providerMode: String) {
    try {
        val providerFactoryClass = Class.forName("com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory")
        val getInstanceMethod = providerFactoryClass.getMethod("getInstance")
        val factory = getInstanceMethod.invoke(null)
        val instanceMethod = FirebaseAppCheck::class.java.getMethod("getInstance")
        val appCheckInstance = instanceMethod.invoke(null)
        val installMethod = FirebaseAppCheck::class.java.getMethod("installAppCheckProviderFactory", com.google.firebase.appcheck.AppCheckProviderFactory::class.java)
        installMethod.invoke(appCheckInstance, factory)

        AppCheckDiagnostics.info = AppCheckRuntimeInfo(
            providerMode = "$providerMode+PlayIntegrity",
            debugTokenExtraPresent = false,
            persistedDebugSecretPresent = false,
            buildConfigTokenPresent = false,
            recaptchaKeyPresent = false,
            installed = true,
            initError = null
        )
        Log.d(TAG, "PlayIntegrityAppCheckProviderFactory installed successfully.")
    } catch (t: Throwable) {
        val err = "Play Integrity provider unavailable: ${t.message}"
        Log.w(TAG, err)
        AppCheckDiagnostics.info = AppCheckRuntimeInfo(
            providerMode = providerMode,
            debugTokenExtraPresent = false,
            persistedDebugSecretPresent = false,
            buildConfigTokenPresent = false,
            recaptchaKeyPresent = false,
            installed = false,
            initError = err
        )
    }
}
