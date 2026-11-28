package com.example.core.firebase

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

enum class EmailAuthErrorCode {
    INVALID_NAME,
    INVALID_EMAIL,
    WEAK_PASSWORD,
    PASSWORD_MISMATCH,
    INVALID_CREDENTIALS,
    EMAIL_IN_USE,
    USER_DISABLED,
    TOO_MANY_REQUESTS,
    NETWORK_ERROR,
    PROVIDER_DISABLED,
    UNKNOWN
}

data class EmailAuthFailure(
    val code: EmailAuthErrorCode,
    val rawMessage: String? = null
)

object PendingAuthProfile {
    @Volatile
    private var pendingDisplayNameByEmail: Pair<String, String>? = null

    fun setPendingDisplayName(email: String, displayName: String) {
        val cleanEmail = email.trim().lowercase()
        val cleanName = displayName.trim().take(120)
        if (cleanEmail.isNotEmpty() && cleanName.isNotEmpty()) {
            pendingDisplayNameByEmail = cleanEmail to cleanName
        }
    }

    fun consumePendingDisplayName(email: String): String? {
        val current = pendingDisplayNameByEmail ?: return null
        val cleanEmail = email.trim().lowercase()
        return if (current.first == cleanEmail) {
            pendingDisplayNameByEmail = null
            current.second
        } else {
            null
        }
    }

    fun clear() {
        pendingDisplayNameByEmail = null
    }
}

private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

fun isValidEmailAddress(email: String): Boolean =
    EMAIL_REGEX.matches(email.trim())

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    trySend(currentUser)
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun signInWithEmailPassword(
    email: String,
    password: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (EmailAuthFailure) -> Unit,
    scope: CoroutineScope
) {
    val cleanEmail = email.trim()
    if (!isValidEmailAddress(cleanEmail)) {
        onAuthError(EmailAuthFailure(EmailAuthErrorCode.INVALID_EMAIL))
        return
    }
    if (password.length < 6) {
        onAuthError(EmailAuthFailure(EmailAuthErrorCode.WEAK_PASSWORD))
        return
    }

    scope.launch {
        try {
            FirebaseAuth.getInstance()
                .signInWithEmailAndPassword(cleanEmail, password)
                .await()
            onAuthSuccess()
        } catch (e: Exception) {
            Log.e("Auth", "Email sign-in failed", e)
            onAuthError(mapFirebaseAuthException(e))
        }
    }
}

fun createAccountWithEmailPassword(
    fullName: String,
    email: String,
    password: String,
    confirmPassword: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (EmailAuthFailure) -> Unit,
    scope: CoroutineScope
) {
    val cleanName = fullName.trim().take(120)
    val cleanEmail = email.trim()

    if (cleanName.length < 2) {
        onAuthError(EmailAuthFailure(EmailAuthErrorCode.INVALID_NAME))
        return
    }
    if (!isValidEmailAddress(cleanEmail)) {
        onAuthError(EmailAuthFailure(EmailAuthErrorCode.INVALID_EMAIL))
        return
    }
    if (password.length < 6) {
        onAuthError(EmailAuthFailure(EmailAuthErrorCode.WEAK_PASSWORD))
        return
    }
    if (password != confirmPassword) {
        onAuthError(EmailAuthFailure(EmailAuthErrorCode.PASSWORD_MISMATCH))
        return
    }

    scope.launch {
        try {
            PendingAuthProfile.setPendingDisplayName(cleanEmail, cleanName)
            val result = FirebaseAuth.getInstance()
                .createUserWithEmailAndPassword(cleanEmail, password)
                .await()
            val user = result.user
            if (user != null) {
                val updates = userProfileChangeRequest {
                    displayName = cleanName
                }
                runCatching { user.updateProfile(updates).await() }
                runCatching { user.reload().await() }
            }
            onAuthSuccess()
        } catch (e: Exception) {
            PendingAuthProfile.clear()
            Log.e("Auth", "Account creation failed", e)
            onAuthError(mapFirebaseAuthException(e))
        }
    }
}

fun sendPasswordResetEmail(
    email: String,
    onSuccess: () -> Unit,
    onError: (EmailAuthFailure) -> Unit,
    scope: CoroutineScope
) {
    val cleanEmail = email.trim()
    if (!isValidEmailAddress(cleanEmail)) {
        onError(EmailAuthFailure(EmailAuthErrorCode.INVALID_EMAIL))
        return
    }

    scope.launch {
        try {
            FirebaseAuth.getInstance()
                .sendPasswordResetEmail(cleanEmail)
                .await()
            onSuccess()
        } catch (e: Exception) {
            Log.e("Auth", "Password reset failed", e)
            onError(mapFirebaseAuthException(e))
        }
    }
}

internal fun mapFirebaseAuthException(e: Exception): EmailAuthFailure {
    val code = when (e) {
        is FirebaseAuthWeakPasswordException -> EmailAuthErrorCode.WEAK_PASSWORD
        is FirebaseAuthUserCollisionException -> EmailAuthErrorCode.EMAIL_IN_USE
        is FirebaseAuthInvalidUserException -> {
            if (e.errorCode == "ERROR_USER_DISABLED") {
                EmailAuthErrorCode.USER_DISABLED
            } else {
                EmailAuthErrorCode.INVALID_CREDENTIALS
            }
        }
        is FirebaseAuthInvalidCredentialsException -> {
            if (e.errorCode == "ERROR_INVALID_EMAIL") {
                EmailAuthErrorCode.INVALID_EMAIL
            } else {
                EmailAuthErrorCode.INVALID_CREDENTIALS
            }
        }
        is FirebaseNetworkException -> EmailAuthErrorCode.NETWORK_ERROR
        is FirebaseAuthException -> {
            val msg = e.message.orEmpty()
            when {
                e.errorCode == "ERROR_OPERATION_NOT_ALLOWED" ||
                    msg.contains("operation is not allowed", ignoreCase = true) ||
                    msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) -> EmailAuthErrorCode.PROVIDER_DISABLED
                msg.contains("TOO_MANY_ATTEMPTS", ignoreCase = true) ||
                    msg.contains("too-many-requests", ignoreCase = true) -> EmailAuthErrorCode.TOO_MANY_REQUESTS
                msg.contains("USER_DISABLED", ignoreCase = true) -> EmailAuthErrorCode.USER_DISABLED
                msg.contains("NETWORK", ignoreCase = true) -> EmailAuthErrorCode.NETWORK_ERROR
                else -> EmailAuthErrorCode.UNKNOWN
            }
        }
        else -> {
            val msg = e.message.orEmpty()
            when {
                msg.contains("operation is not allowed", ignoreCase = true) ||
                    msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) -> EmailAuthErrorCode.PROVIDER_DISABLED
                msg.contains("TOO_MANY_ATTEMPTS", ignoreCase = true) ||
                    msg.contains("too-many-requests", ignoreCase = true) -> EmailAuthErrorCode.TOO_MANY_REQUESTS
                msg.contains("USER_DISABLED", ignoreCase = true) -> EmailAuthErrorCode.USER_DISABLED
                msg.contains("NETWORK", ignoreCase = true) -> EmailAuthErrorCode.NETWORK_ERROR
                else -> EmailAuthErrorCode.UNKNOWN
            }
        }
    }
    return EmailAuthFailure(code = code, rawMessage = e.localizedMessage)
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val auth = FirebaseAuth.getInstance()
    if (auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    if (clientId.isEmpty()) {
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
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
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
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: please sign in with Email & Password.")
        return
    }
    if (clientId.isEmpty()) {
        onAuthError("Google Sign-In is not configured in this build. Please sign in with Email & Password.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val activityContext = context as? Activity
                ?: throw IllegalStateException("Activity context required for Credential Manager")
            val cred = credentialManager.getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                FirebaseAuth.getInstance()
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed")
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                PendingAuthProfile.clear()
                FirebaseAuth.getInstance().signOut()
                onSignOutComplete()
            }
        }
    }
}
