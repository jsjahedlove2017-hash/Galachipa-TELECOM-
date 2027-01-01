package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.UnknownHostException

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun isPlaceholderClientId(clientId: String): Boolean =
    clientId.isBlank() || clientId.contains("placeholder", ignoreCase = true) || clientId.startsWith("000000000000-")

fun friendlyGoogleAuthError(error: Throwable): String {
    val raw = buildString {
        append(error::class.java.simpleName)
        if (!error.message.isNullOrBlank()) append(": ").append(error.message)
        error.cause?.message?.let { append(" | ").append(it) }
    }
    val lower = raw.lowercase()
    return when {
        error is GetCredentialCancellationException ->
            "Google Sign-In বাতিল করা হয়েছে। অফলাইন লোকাল মোড ও PIN 3247 চালু আছে।"
        error is FirebaseNetworkException ||
            error is UnknownHostException ||
            error is IOException ||
            "network" in lower || "timeout" in lower || "unable to resolve host" in lower ->
            "নেটওয়ার্ক সমস্যা: ইন্টারনেট সংযোগ চেক করে আবার চেষ্টা করুন। অফলাইন লোকাল মোড ও PIN 3247 চালু আছে।"
        error is NoCredentialException ->
            "এই ডিভাইসে Google অ্যাকাউন্ট পাওয়া যায়নি অথবা Firebase SHA-1 কনফিগ ম্যাচ করেনি। অফলাইন মোড ও PIN 3247 চালু আছে।"
        "placeholder" in lower || "invalid_client" in lower || "invalid api key" in lower || "api_key_invalid" in lower ->
            "Firebase কনফিগ (google-services.json) সঠিক নয়। GitHub Secrets-এ GOOGLE_SERVICES_JSON যোগ করে পুনরায় বিল্ড করুন।"
        "developer_error" in lower || "28444" in lower || "12500" in lower || "sha-1" in lower || "sha1" in lower || ": 10" in lower || "code: 10" in lower || "reauth" in lower ->
            "Firebase/SHA-1 কনফিগারেশন মিলেনি (DEVELOPER_ERROR)। এই APK-এর debug/release SHA-1 Firebase Console-এ যোগ করুন।"
        error is FirebaseAuthException && error.errorCode == "ERROR_OPERATION_NOT_ALLOWED" ->
            "Firebase Console-এ Google Sign-In প্রোভাইডার চালু নেই। অফলাইন মোড ও PIN 3247 চালু আছে।"
        error is FirebaseAuthException ->
            "Firebase Auth ত্রুটি (${error.errorCode}): ${error.localizedMessage ?: "পুনরায় চেষ্টা করুন"}। অফলাইন মোড চালু আছে।"
        error is GetCredentialException ->
            "Google Sign-In সম্পন্ন হয়নি (${error.type})। Firebase/SHA-1 বা নেটওয়ার্ক চেক করুন। অফলাইন মোড চালু আছে।"
        else ->
            "Sign-In ব্যর্থ হয়েছে: ${error.localizedMessage ?: error::class.java.simpleName}। অফলাইন লোকাল মোড ও PIN 3247 চালু আছে।"
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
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
    if (isPlaceholderClientId(clientId)) {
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
        } catch (_: NoCredentialException) {
            onUnauthenticated()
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
    val activity = context.findActivity() ?: run {
        onAuthError("Activity পাওয়া যায়নি। আবার চেষ্টা করুন।")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Firebase কনফিগারেশন (default_web_client_id) পাওয়া যায়নি। google-services.json চেক করুন।")
        return
    }
    if (isPlaceholderClientId(clientId)) {
        onAuthError("এই APK-এ আসল Firebase কনফিগ (google-services.json) যুক্ত করা হয়নি। GitHub Secrets-এ GOOGLE_SERVICES_JSON যোগ করে পুনরায় বিল্ড করুন। অফলাইন মোড ও PIN 3247 চালু আছে।")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("অপ্রত্যাশিত ক্রেডেনশিয়াল টাইপ পাওয়া গেছে। আবার চেষ্টা করুন।")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
            onAuthError(friendlyGoogleAuthError(e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed: ${e::class.java.simpleName} ${e.message}", e)
            onAuthError(friendlyGoogleAuthError(e))
        }
    }
}

fun signOutFromGoogle(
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
                Firebase.auth.signOut()
                withContext(Dispatchers.Main.immediate) {
                    onSignOutComplete()
                }
            }
        }
    }
}

@Composable
fun GoogleSignInButton(
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier,
    buttonText: String = "Sign in with Google",
    onClickStart: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    Button(
        onClick = {
            isLoading = true
            onClickStart()
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
                scope = scope,
                onAuthCancelled = { isLoading = false }
            )
        },
        enabled = !isLoading,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("google_sign_in_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.5.dp
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = buttonText,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = buttonText,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
