package com.example.showroom.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Base64
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

/**
 * Dados seguros do jogador autenticado com conta Google.
 * O token de sessão fica apenas em memória (nunca gravado em disco ou logs).
 */
data class GooglePlayerProfile(
    val id: String,
    val displayName: String,
    val avatarUrl: String?,
    val idToken: String
)

sealed class GoogleAuthState {
    data object SignedOut : GoogleAuthState()
    data object Loading : GoogleAuthState()
    data class SignedIn(val profile: GooglePlayerProfile) : GoogleAuthState()
    data class Error(
        val message: String,
        val isConfigMissing: Boolean = false,
        val isCancelled: Boolean = false
    ) : GoogleAuthState()
}

/**
 * Gerenciador moderno de autenticação Google usando Android Credential Manager +
 * Google Identity Services (`googleid`).
 *
 * - Suporta login silencioso automático ao abrir o jogo
 * - Suporta login manual via botão com nonce criptográfico
 * - Recupera ID, nome e avatar HTTPS do jogador
 * - Trata ausência de configuração, cancelamento e falhas de rede sem travar o jogo
 */
class GoogleAuthManager(context: Context) {

    private val appContext = context.applicationContext
    private val credentialManager = CredentialManager.create(appContext)
    private val secureRandom = SecureRandom()

    private val _authState = MutableStateFlow<GoogleAuthState>(GoogleAuthState.SignedOut)
    val authState: StateFlow<GoogleAuthState> = _authState.asStateFlow()

    private val webClientId: String
        get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()

    val isConfigured: Boolean
        get() = webClientId.isNotEmpty() &&
            !webClientId.startsWith("YOUR_", ignoreCase = true) &&
            !webClientId.startsWith("REPLACE_", ignoreCase = true) &&
            webClientId.endsWith(".apps.googleusercontent.com")

    /**
     * Tenta restaurar uma conta Google já autorizada silenciosamente ao abrir o jogo.
     * Nunca exibe erro bloqueante nem interrompe o carregamento do jogo.
     */
    suspend fun trySilentSignIn(activity: Activity) {
        if (!isConfigured) {
            _authState.value = GoogleAuthState.SignedOut
            return
        }
        if (_authState.value is GoogleAuthState.SignedIn) return

        try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .setServerClientId(webClientId)
                .setNonce(generateNonce())
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = credentialManager.getCredential(
                request = request,
                context = activity
            )
            val profile = extractProfile(response)
            _authState.value = if (profile != null) {
                GoogleAuthState.SignedIn(profile)
            } else {
                GoogleAuthState.SignedOut
            }
        } catch (_: NoCredentialException) {
            _authState.value = GoogleAuthState.SignedOut
        } catch (_: GetCredentialCancellationException) {
            _authState.value = GoogleAuthState.SignedOut
        } catch (_: GetCredentialException) {
            _authState.value = GoogleAuthState.SignedOut
        } catch (_: Exception) {
            _authState.value = GoogleAuthState.SignedOut
        }
    }

    /**
     * Inicia o fluxo interativo "Entrar com Google" acionado pelo jogador.
     */
    suspend fun signIn(activity: Activity): Result<GooglePlayerProfile> {
        if (!isConfigured) {
            val msg = appContext.getString(R.string.auth_missing_config_message)
            _authState.value = GoogleAuthState.Error(msg, isConfigMissing = true)
            return Result.failure(IllegalStateException(msg))
        }

        _authState.value = GoogleAuthState.Loading
        return try {
            val signInOption = GetSignInWithGoogleOption.Builder(webClientId)
                .setNonce(generateNonce())
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val response = credentialManager.getCredential(
                request = request,
                context = activity
            )
            val profile = extractProfile(response)
            if (profile != null) {
                _authState.value = GoogleAuthState.SignedIn(profile)
                Result.success(profile)
            } else {
                val msg = appContext.getString(R.string.auth_error_message)
                _authState.value = GoogleAuthState.Error(msg)
                Result.failure(IllegalStateException(msg))
            }
        } catch (_: GetCredentialCancellationException) {
            val msg = appContext.getString(R.string.auth_cancelled_message)
            _authState.value = GoogleAuthState.Error(msg, isCancelled = true)
            Result.failure(InterruptedException(msg))
        } catch (_: NoCredentialException) {
            val msg = appContext.getString(R.string.auth_error_message)
            _authState.value = GoogleAuthState.Error(msg)
            Result.failure(IllegalStateException(msg))
        } catch (_: GetCredentialException) {
            val msg = appContext.getString(R.string.auth_error_message)
            _authState.value = GoogleAuthState.Error(msg)
            Result.failure(IllegalStateException(msg))
        } catch (_: Exception) {
            val msg = appContext.getString(R.string.auth_error_message)
            _authState.value = GoogleAuthState.Error(msg)
            Result.failure(IllegalStateException(msg))
        }
    }

    /**
     * Desconecta a conta Google e limpa o estado de credencial local do Credential Manager.
     */
    suspend fun signOut() {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
            // Mantém o app estável mesmo se o serviço estiver indisponível
        } finally {
            _authState.value = GoogleAuthState.SignedOut
        }
    }

    fun clearErrorToSignedOut() {
        if (_authState.value is GoogleAuthState.Error) {
            _authState.value = GoogleAuthState.SignedOut
        }
    }

    private fun extractProfile(response: GetCredentialResponse): GooglePlayerProfile? {
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return try {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val rawAvatar = googleCred.profilePictureUri?.toString()
                val safeAvatar = rawAvatar?.takeIf { it.startsWith("https://", ignoreCase = true) }
                val fallbackName = googleCred.id.substringBefore("@").ifBlank { "Piloto" }
                GooglePlayerProfile(
                    id = googleCred.id,
                    displayName = googleCred.displayName?.takeIf { it.isNotBlank() } ?: fallbackName,
                    avatarUrl = safeAvatar,
                    idToken = googleCred.idToken
                )
            } catch (_: GoogleIdTokenParsingException) {
                null
            }
        }
        return null
    }

    private fun generateNonce(): String {
        val bytes = ByteArray(24)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}

/**
 * Resolve com segurança a Activity subjacente a partir de um Context Compose.
 */
fun Context.findHostActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
