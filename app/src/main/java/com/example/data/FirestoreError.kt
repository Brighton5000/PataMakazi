package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        if (BuildConfig.DEBUG) {
            val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            val providerInfoList = currentUser?.providerData?.map { provider ->
                JSONObject().apply {
                    put("providerId", provider.providerId)
                }
            } ?: emptyList()

            val authInfoJson = JSONObject().apply {
                put("hasUser", currentUser != null)
                put("emailVerified", currentUser?.isEmailVerified)
                put("providers", JSONArray(providerInfoList))
            }
            put("authInfo", authInfoJson)
        }
    }

    val jsonString = errorInfoJson.toString()
    if (BuildConfig.DEBUG) {
        Log.e("FirestoreError", "Firestore Error: $jsonString")
    } else {
        val code = (rootError as? FirebaseFirestoreException)?.code?.name ?: "UNKNOWN"
        Log.e("FirestoreError", "Firestore ${operationType.value} failed ($code)")
    }
    return jsonString
}

fun friendlyFirestoreMessage(error: Throwable): String {
    val msg = error.message.orEmpty()
    return when {
        msg.contains("PERMISSION_DENIED", ignoreCase = true) ->
            "Huna ruhusa ya kufanya kitendo hiki. Tafadhali hakikisha umeingia sahihi."
        msg.contains("UNAVAILABLE", ignoreCase = true) ->
            "Mtandao haupatikani kwa sasa. Tafadhali jaribu tena."
        msg.contains("Quota exceeded", ignoreCase = true) ->
            "Kikomo cha matumizi ya hifadhidata ya bure kimefikiwa kwa leo."
        else -> error.localizedMessage ?: "Hitilafu imetokea. Tafadhali jaribu tena."
    }
}
