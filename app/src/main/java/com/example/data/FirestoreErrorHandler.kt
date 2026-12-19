package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONObject

private const val TAG = "FirestoreError"

enum class OperationType(val wire: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
) {
    val auth = Firebase.auth
    val safeMessage = redactSecrets(error.message ?: error::class.java.simpleName).take(240)
    val safePath = redactSecrets(path.orEmpty()).take(160)
    val payload = JSONObject().apply {
        put("error", safeMessage)
        put("operationType", operationType.wire)
        put("path", safePath)
        put("authenticated", auth.currentUser != null)
    }
    if (BuildConfig.DEBUG) {
        Log.e(TAG, "Firestore Error: $payload", error)
    } else {
        Log.e(TAG, "Firestore Error: $payload")
    }
}

fun friendlyFirestoreMessage(error: Throwable, isVietnamese: Boolean): String {
    val fsErr = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    return when (fsErr?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            if (isVietnamese) "Bị từ chối quyền truy cập Firestore. Vui lòng kiểm tra phiên đăng nhập Google."
            else "Permission denied by Firestore security rules. Please verify your Google session."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            if (isVietnamese) "Không kết nối được Cloud Firestore (mất mạng hoặc máy chủ tạm gián đoạn)."
            else "Cloud Firestore is currently unavailable (offline or transient outage)."
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
            if (isVietnamese) "Hết thời gian chờ phản hồi từ Firestore. Vui lòng thử lại."
            else "Firestore request timed out. Please try again."
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            if (isVietnamese) "Đã vượt hạn mức Firestore tạm thời."
            else "Firestore quota temporarily exhausted."
        else -> error.localizedMessage ?: if (isVietnamese) "Lỗi đồng bộ dữ liệu Firestore." else "Firestore sync error."
    }
}
