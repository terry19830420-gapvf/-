package com.example.data.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "AppCheckInit"

// App Check contract keys defined by the Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
var firebaseInitDiagnostic: String? = null
    private set

fun firebaseProjectIdOrNull(context: Context): String? = runCatching {
    FirebaseApp.getApps(context).firstOrNull()?.options?.projectId?.takeIf { it.isNotBlank() }
}.getOrNull()

fun readDebugAppCheckToken(context: Context): String? {
    if (!BuildConfig.DEBUG) return null
    return runCatching {
        val app = FirebaseApp.getApps(context).firstOrNull() ?: return null
        val prefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX${app.persistenceKey}",
            Context.MODE_PRIVATE,
        )
        prefs.getString(DEBUG_SECRET_KEY, null)?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

/**
 * Reads the persisted App Check debug UUID secret, or triggers a single local
 * [FirebaseAppCheck.getAppCheckToken] call so [DebugAppCheckProviderFactory] generates
 * and persists one first (even if the backend returns HTTP 403 prior to registration).
 */
suspend fun ensureAndReadDebugAppCheckToken(context: Context): String? {
    if (!BuildConfig.DEBUG || firebaseInitDiagnostic != null) return null
    readDebugAppCheckToken(context)?.let { return it }
    if (FirebaseApp.getApps(context).isEmpty()) return null

    withContext(Dispatchers.IO) {
        withTimeoutOrNull(5_000L) {
            runCatching {
                suspendCancellableCoroutine<Unit> { cont ->
                    FirebaseAppCheck.getInstance()
                        .getAppCheckToken(false)
                        .addOnCompleteListener {
                            if (cont.isActive) cont.resume(Unit)
                        }
                }
            }
        }
    }
    return readDebugAppCheckToken(context)
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val googleAppIdRes = context.resources.getIdentifier(
            "google_app_id",
            "string",
            context.packageName,
        )
        if (googleAppIdRes == 0 || context.getString(googleAppIdRes).isBlank()) {
            firebaseInitDiagnostic = "APK 未打包 google-services.json（請確認已同步至 GitHub）"
            Log.e(TAG, "Missing google_app_id resource; Firebase AI cannot initialize.")
            return
        }

        if (FirebaseApp.getApps(context).isEmpty()) {
            val initialized = FirebaseApp.initializeApp(context)
            if (initialized == null) {
                firebaseInitDiagnostic = "FirebaseApp 初始化失敗，請確認 google-services.json"
                Log.e(TAG, "FirebaseApp.initializeApp returned null.")
                return
            }
        }
        firebaseInitDiagnostic = null

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE,
                )
                // Must use synchronous commit() so the secret is stored before provider init.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance(),
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val resId = context.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                context.packageName,
            )
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey),
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    firebaseInitDiagnostic = "recaptcha_site_key 為空，正式版 App Check 無法啟動"
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                firebaseInitDiagnostic = "缺少 recaptcha_site_key 設定，正式版 App Check 無法啟動"
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        firebaseInitDiagnostic = e.localizedMessage ?: "Firebase 初始化例外錯誤"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
