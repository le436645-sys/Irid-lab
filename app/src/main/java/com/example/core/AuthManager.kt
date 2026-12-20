package com.example.core

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.example.BuildConfig
import com.example.data.redactSecrets
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Không tìm thấy ngữ cảnh Activity để mở đăng nhập Google.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Thiếu cấu hình default_web_client_id từ google-services.json.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val result = try {
                credentialManager.getCredential(activity, primaryRequest)
            } catch (_: NoCredentialException) {
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activity, fallbackRequest)
            }

            val cred = result.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Loại thông tin đăng nhập Google không hợp lệ.")
            }
        } catch (e: GetCredentialCancellationException) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Google Sign-In cancelled or dismissed: ${redactSecrets(e.message.orEmpty())}", e)
            }
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.e(TAG, "Google Sign-In failed: ${redactSecrets(e.message.orEmpty())}", e)
            } else {
                Log.e(TAG, "Google Sign-In failed (${e::class.java.simpleName})")
            }
            onAuthError(formatAuthErrorMessage(e))
        }
    }
}

private fun formatAuthErrorMessage(e: Exception): String {
    val raw = e.localizedMessage.orEmpty()
    val lower = raw.lowercase()
    return when {
        "28444" in lower || "developer console" in lower || "10:" in lower || "[10]" in lower ->
            "Lỗi chữ ký APK (SHA-1) chưa khớp Firebase/Google OAuth (mã 28444/10). Nếu bạn build APK trên GitHub, hãy đảm bảo đã có file debug.keystore.base64 ở thư mục gốc repo rồi build lại."
        e is NoCredentialException ->
            "Không tìm thấy tài khoản Google khả dụng trên thiết bị. Hãy kiểm tra đã đăng nhập tài khoản Google trong Cài đặt máy và cập nhật Google Play Services."
        e is GetCredentialProviderConfigurationException || e is GetCredentialUnsupportedException ->
            "Thiết bị chưa hỗ trợ Credential Manager hoặc thiếu Google Play Services."
        "16" in lower && ("reauth" in lower || "developer" in lower || "caller" in lower) ->
            "Xác thực Google bị từ chối do chữ ký APK không khớp với SHA-1 đã đăng ký trên Firebase ($raw)."
        "network" in lower || "timeout" in lower || "unable to resolve" in lower ->
            "Không thể kết nối máy chủ Google/Firebase. Vui lòng kiểm tra kết nối mạng."
        e is GetCredentialException && raw.isNotBlank() ->
            "Đăng nhập Google thất bại: $raw"
        raw.isNotBlank() -> raw
        else -> "Đăng nhập Google thất bại."
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "Failed to clear credential state: ${redactSecrets(e.message.orEmpty())}")
                } else {
                    Log.w(TAG, "Failed to clear credential state (${e::class.java.simpleName})")
                }
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
