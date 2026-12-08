package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Lightweight Firebase Cloud Functions v2 HTTPS Callable bridge using Firebase Auth ID Token
 * and standard HttpURLConnection (requires no extra Play Services Functions SDK dependency).
 *
 * Flip [SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED] to `true` after deploying `/functions` with:
 *   firebase deploy --only functions
 *   firebase deploy --only firestore:rules  (after swapping firestore.strict.rules -> firestore.rules)
 */
object CloudFunctionsBridge {

    // Live AI Studio sandbox runs Firestore atomic transactions governed by firestore.rules.
    // Set to `true` once Cloud Functions in /functions are deployed to Firebase Blaze.
    const val SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED: Boolean = false

    private const val FUNCTIONS_REGION = "us-central1"
    private const val FIREBASE_PROJECT_ID = "gen-lang-client-0350278537"

    suspend fun callFunction(
        functionName: String,
        payload: Map<String, Any?> = emptyMap(),
        auth: FirebaseAuth = Firebase.auth
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val user = auth.currentUser
                ?: return@withContext Result.failure(IllegalStateException("User not signed in"))
            val idToken = user.getIdToken(false).await().token
                ?: return@withContext Result.failure(IllegalStateException("Missing Firebase ID token"))

            val url = URL("https://$FUNCTIONS_REGION-$FIREBASE_PROJECT_ID.cloudfunctions.net/$functionName")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 12_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer $idToken")
            }

            val bodyJson = JSONObject().put("data", JSONObject(payload)).toString()
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(bodyJson)
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val rawResponse = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()

            if (code !in 200..299) {
                val errMsg = runCatching {
                    JSONObject(rawResponse).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty().ifBlank { "Server function error ($code)" }
                return@withContext Result.failure(IllegalStateException(errMsg))
            }

            val parsed = JSONObject(rawResponse)
            val resultObj = parsed.optJSONObject("result") ?: parsed
            Result.success(resultObj)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
