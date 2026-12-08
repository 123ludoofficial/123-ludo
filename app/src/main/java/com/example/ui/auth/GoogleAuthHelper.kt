package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.LocalProfileCacheStore
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import android.util.Patterns
import androidx.credentials.exceptions.NoCredentialException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

private const val AUTH_TIMEOUT_MS = 18_000L
private const val AUTO_RESTORE_TIMEOUT_MS = 8_000L
private val guestSignInInFlight = AtomicBoolean(false)

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    // Restores persisted Guest (anonymous), Google, or Email sessions automatically
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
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
            val result = withTimeoutOrNull(AUTO_RESTORE_TIMEOUT_MS) {
                val cred = credentialManager.getCredential(context, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    true
                } else {
                    false
                }
            }
            if (result == true) onAuthSuccess() else onUnauthenticated()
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
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val activity = context as? Activity
                ?: return@launch onAuthError("Activity context unavailable for Google Sign-In")
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                withTimeout(AUTH_TIMEOUT_MS) {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                }
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                onAuthError("Google Sign-In timed out on a slow connection. Please retry.")
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(mapAuthErrorMessage(e, "Google Sign-In failed"))
        }
    }
}

fun signInAsGuest(
    context: Context,
    onFirebaseAuthSuccess: () -> Unit,
    onLocalGuestFallback: (localGuestUid: String) -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onFirebaseAuthSuccess()
        return
    }
    if (!guestSignInInFlight.compareAndSet(false, true)) {
        return
    }
    scope.launch {
        try {
            withTimeout(10_000L) {
                Firebase.auth.signInAnonymously().await()
            }
            onFirebaseAuthSuccess()
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.w("Auth", "Anonymous auth timed out; activating Local Guest mode.")
                val localGuest = LocalProfileCacheStore(context).createOrResumeLocalGuestSession()
                onLocalGuestFallback(localGuest.userId)
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (isAnonymousAuthUnavailableError(e)) {
                Log.i("Auth", "Anonymous auth disabled on backend; activating Local Guest mode.")
            } else {
                Log.w("Auth", "Anonymous auth unavailable (${e.message}); activating Local Guest mode.")
            }
            val localGuest = LocalProfileCacheStore(context).createOrResumeLocalGuestSession()
            onLocalGuestFallback(localGuest.userId)
        } finally {
            guestSignInInFlight.set(false)
        }
    }
}

internal fun isAnonymousAuthUnavailableError(e: Throwable): Boolean {
    if (e is FirebaseAuthException) {
        val code = e.errorCode
        if (code == "ERROR_OPERATION_NOT_ALLOWED" ||
            code == "CONFIGURATION_NOT_FOUND" ||
            code == "ADMIN_ONLY_OPERATION" ||
            code == "ERROR_ADMIN_ONLY_OPERATION"
        ) {
            return true
        }
    }
    val fullMsg = generateSequence(e) { it.cause }
        .mapNotNull { it.message }
        .joinToString(" ")
    return fullMsg.contains("ADMIN_ONLY_OPERATION", ignoreCase = true) ||
        fullMsg.contains("admin-restricted-operation", ignoreCase = true) ||
        fullMsg.contains("restricted to administrators", ignoreCase = true) ||
        fullMsg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
        fullMsg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true)
}

fun signInWithEmail(
    email: String,
    password: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    val cleanEmail = email.trim()
    if (cleanEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
        onAuthError("Please enter a valid email address.")
        return
    }
    if (password.length < 6) {
        onAuthError("Password must be at least 6 characters.")
        return
    }
    scope.launch {
        try {
            withTimeout(AUTH_TIMEOUT_MS) {
                Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await()
            }
            onAuthSuccess()
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                onAuthError("Email sign-in timed out. Check your connection and retry.")
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e("Auth", "Email sign-in failed", e)
            onAuthError(mapAuthErrorMessage(e, "Email login failed"))
        }
    }
}

fun sendPasswordReset(
    email: String,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val cleanEmail = email.trim()
    if (cleanEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
        onError("Enter your registered email address first.")
        return
    }
    scope.launch {
        try {
            withTimeout(AUTH_TIMEOUT_MS) {
                Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
            }
            onSuccess("Password reset link sent to $cleanEmail")
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                onError("Request timed out. Check your internet connection and retry.")
            } else {
                throw e
            }
        } catch (e: Exception) {
            onError(mapAuthErrorMessage(e, "Could not send password reset email"))
        }
    }
}

fun linkGuestWithGoogle(
    context: Context,
    credentialManager: CredentialManager,
    onLinkSuccess: (email: String) -> Unit,
    onLinkError: (String) -> Unit,
    onCancelled: () -> Unit = {},
    scope: CoroutineScope
) {
    val user = Firebase.auth.currentUser
    if (user == null) {
        LocalProfileCacheStore(context).prepareLocalGuestMigrationIfActive()
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                val signedEmail = Firebase.auth.currentUser?.email.orEmpty()
                onLinkSuccess(signedEmail)
            },
            onAuthError = onLinkError,
            scope = scope,
            onAuthCancelled = onCancelled
        )
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onLinkError("Google configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val activity = context as? Activity
                ?: return@launch onLinkError("Activity context unavailable for Google linking")
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val result = withTimeout(AUTH_TIMEOUT_MS) {
                    user.linkWithCredential(firebaseCred).await()
                }
                val linkedEmail = (result.user?.email ?: googleCred.id).trim().take(120)
                onLinkSuccess(linkedEmail)
            } else {
                onLinkError("Unexpected Google credential returned")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google link cancelled: ${e.message}")
            onCancelled()
        } catch (e: FirebaseAuthUserCollisionException) {
            onLinkError("This Google account is already linked to another 123 Ludo account. Pick another Google account or sign out to switch — your guest coins & ID remain untouched.")
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                onLinkError("Google linking timed out. Please retry on a stable connection.")
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e("Auth", "Google account linking failed", e)
            onLinkError(mapAuthErrorMessage(e, "Could not link Google account"))
        }
    }
}

fun linkGuestWithEmail(
    email: String,
    password: String,
    onLinkSuccess: (email: String) -> Unit,
    onLinkError: (String) -> Unit,
    scope: CoroutineScope
) {
    val user = Firebase.auth.currentUser
    if (user == null) {
        onLinkError("No active player session to upgrade.")
        return
    }
    val cleanEmail = email.trim()
    if (cleanEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
        onLinkError("Please enter a valid email address.")
        return
    }
    if (password.length < 6) {
        onLinkError("Choose a password with at least 6 characters.")
        return
    }
    scope.launch {
        try {
            val cred = EmailAuthProvider.getCredential(cleanEmail, password)
            withTimeout(AUTH_TIMEOUT_MS) {
                user.linkWithCredential(cred).await()
            }
            onLinkSuccess(cleanEmail.take(120))
        } catch (e: FirebaseAuthUserCollisionException) {
            onLinkError("An account with this email already exists. Use 'Login with Existing Account' or choose another email — your guest data stays safe.")
        } catch (e: FirebaseAuthWeakPasswordException) {
            onLinkError("Password is too weak. Use at least 6 characters.")
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            onLinkError("Please enter a valid email address.")
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                onLinkError("Account upgrade timed out. Check your internet connection and retry.")
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e("Auth", "Email linking failed", e)
            onLinkError(mapAuthErrorMessage(e, "Could not link email account"))
        }
    }
}

internal fun mapAuthErrorMessage(e: Throwable, fallback: String): String {
    if (e is TimeoutCancellationException) {
        return "Connection timed out. Check your internet and try again."
    }
    if (e is FirebaseNetworkException) {
        return "No internet connection. Please connect to the internet and try again."
    }
    if (e is FirebaseTooManyRequestsException) {
        return "Too many login attempts right now. Please wait a moment and try again."
    }
    if (e is NoCredentialException) {
        return "No Google account found on this device. Add a Google account or continue as Guest."
    }
    if (e is FirebaseAuthException) {
        return when (e.errorCode) {
            "ERROR_OPERATION_NOT_ALLOWED", "CONFIGURATION_NOT_FOUND" ->
                "This sign-in provider is not enabled yet in Firebase Console (Authentication -> Sign-in method)."
            "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" ->
                "Invalid email or password. Please check your credentials."
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "Network unavailable. Check your internet connection and retry."
            "ERROR_USER_DISABLED" ->
                "This account has been disabled."
            "ERROR_PROVIDER_ALREADY_LINKED" ->
                "This guest account is already linked to that login provider."
            else -> e.localizedMessage ?: fallback
        }
    }
    val raw = e.localizedMessage ?: fallback
    return when {
        raw.contains("ADMIN_ONLY_OPERATION", ignoreCase = true) ||
            raw.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
            "Enable Anonymous / Email sign-in inside Firebase Console -> Authentication -> Sign-in method."
        raw.contains("network", ignoreCase = true) ||
            raw.contains("unable to resolve host", ignoreCase = true) ->
            "Network unavailable. Check your internet connection and retry."
        else -> raw
    }
}

fun signOutWithCleanup(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                withTimeoutOrNull(3_000L) {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
