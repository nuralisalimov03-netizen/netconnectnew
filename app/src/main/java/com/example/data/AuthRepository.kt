package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.util.Patterns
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
import com.google.firebase.Firebase
import com.google.firebase.app
import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object AuthRepository {
  private const val TAG = "Auth"
  private const val PREFS_NAME = "netconnect_auth_prefs"
  private const val KEY_PENDING_EMAIL = "pending_email_link_address"

  private tailrec fun Context.findActivity(): Activity? =
    when (this) {
      is Activity -> this
      is ContextWrapper -> baseContext.findActivity()
      else -> null
    }

  fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
  ) {
    if (Firebase.auth.currentUser != null) {
      onAuthSuccess()
      return
    }
    val clientId =
      try {
        context.getString(R.string.default_web_client_id)
      } catch (_: Exception) {
        onUnauthenticated()
        return
      }
    val googleIdOption =
      GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
    scope.launch {
      try {
        val cred = credentialManager.getCredential(context, request).credential
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
          val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
          Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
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
    onAuthCancelled: () -> Unit = {},
  ) {
    val clientId =
      try {
        context.getString(R.string.default_web_client_id)
      } catch (_: Exception) {
        onAuthError("Конфигурация Google Sign-In не найдена (default_web_client_id)")
        return
      }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
    scope.launch {
      try {
        val activity = context.findActivity()
        val result =
          if (activity != null) {
            credentialManager.getCredential(activity, request)
          } else {
            credentialManager.getCredential(context, request)
          }
        val cred = result.credential
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
          val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
          Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
          onAuthSuccess()
        } else {
          onAuthError("Неожиданный тип учетных данных")
        }
      } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
        onAuthCancelled()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Google Sign-In failed", e)
        onAuthError(e.localizedMessage ?: "Ошибка входа через Google")
      }
    }
  }

  fun getSavedPendingEmail(context: Context): String {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getString(KEY_PENDING_EMAIL, "").orEmpty()
  }

  private fun savePendingEmail(context: Context, email: String) {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_PENDING_EMAIL, email).apply()
  }

  private fun clearPendingEmail(context: Context) {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().remove(KEY_PENDING_EMAIL).apply()
  }

  fun sendEmailSignInLink(
    context: Context,
    email: String,
    onLinkSent: (String) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
  ) {
    val cleanEmail = email.trim()
    if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
      onAuthError("Введите корректный адрес электронной почты")
      return
    }
    val projectId =
      runCatching { Firebase.app.options.projectId }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: "gen-lang-client-0466973262"

    val actionCodeSettings =
      ActionCodeSettings.newBuilder()
        .setUrl("https://$projectId.firebaseapp.com/auth")
        .setHandleCodeInApp(true)
        .setAndroidPackageName(context.packageName, true, null)
        .build()

    scope.launch {
      try {
        Firebase.auth.sendSignInLinkToEmail(cleanEmail, actionCodeSettings).await()
        savePendingEmail(context, cleanEmail)
        onLinkSent(cleanEmail)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Email link send failed", e)
        val raw = e.message.orEmpty()
        val errorCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
        val msg =
          if (
            errorCode.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
            raw.contains("OPERATION_NOT_ALLOWED", ignoreCase = true)
          ) {
            "Вход по ссылке на почту отключен в Firebase Console. Включите «Ссылка для входа по электронной почте» в Authentication -> Sign-in method."
          } else {
            e.localizedMessage ?: "Не удалось отправить письмо со ссылкой для входа"
          }
        onAuthError(msg)
      }
    }
  }

  fun isSignInEmailLink(link: String?): Boolean {
    val clean = link?.trim().orEmpty()
    if (clean.isEmpty()) return false
    return runCatching { Firebase.auth.isSignInWithEmailLink(clean) }.getOrDefault(false)
  }

  fun completeEmailLinkSignIn(
    context: Context,
    emailLink: String,
    explicitEmail: String?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
  ) {
    val cleanLink = emailLink.trim()
    if (!isSignInEmailLink(cleanLink)) {
      onAuthError("Вставленная ссылка не является действительной ссылкой входа Firebase")
      return
    }
    val resolvedEmail =
      explicitEmail?.trim()?.takeIf { it.isNotBlank() }
        ?: getSavedPendingEmail(context).trim()

    if (!Patterns.EMAIL_ADDRESS.matcher(resolvedEmail).matches()) {
      onAuthError("Укажите email, на который была отправлена ссылка входа")
      return
    }

    scope.launch {
      try {
        Firebase.auth.signInWithEmailLink(resolvedEmail, cleanLink).await()
        clearPendingEmail(context)
        onAuthSuccess()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Email link sign-in failed", e)
        onAuthError(e.localizedMessage ?: "Ссылка недействительна или уже была использована")
      }
    }
  }

  fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
  ) {
    scope.launch {
      withContext(NonCancellable) {
        try {
          credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
          Log.w(TAG, "Failed to clear credential state: ${e.message}")
        } finally {
          Firebase.auth.signOut()
          onSignOutComplete()
        }
      }
    }
  }
}
