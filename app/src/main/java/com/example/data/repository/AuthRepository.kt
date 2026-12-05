package com.example.data.repository

import android.content.Context
import android.util.Log
import android.util.Patterns
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.example.domain.auth.AuthResult
import com.example.domain.auth.AuthUser
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"
private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "whatsbot_auth")

class AuthRepository(private val context: Context) {

    private object PreferencesKeys {
        val USER_UID = stringPreferencesKey("auth_user_uid")
        val USER_EMAIL = stringPreferencesKey("auth_user_email")
        val USER_NAME = stringPreferencesKey("auth_user_name")
        val USER_PHOTO = stringPreferencesKey("auth_user_photo")
        val USER_PROVIDER = stringPreferencesKey("auth_user_provider")
        val IS_LOGGED_IN = booleanPreferencesKey("auth_is_logged_in")
    }

    private val firebaseAuth: FirebaseAuth? by lazy {
        try {
            Firebase.auth
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize FirebaseAuth", e)
            null
        }
    }

    val currentUser: Flow<AuthUser?> = callbackFlow {
        val auth = firebaseAuth
        if (auth == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }

        val listener = FirebaseAuth.AuthStateListener { fbAuth ->
            trySend(fbAuth.currentUser?.toAuthUser())
        }
        trySend(auth.currentUser?.toAuthUser())
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    val isLoggedIn: Flow<Boolean> = currentUser.map { it != null }

    suspend fun saveLocalSession(user: AuthUser) {
        try {
            context.authDataStore.edit { prefs ->
                prefs[PreferencesKeys.USER_UID] = user.uid
                prefs[PreferencesKeys.USER_EMAIL] = user.email ?: ""
                prefs[PreferencesKeys.USER_NAME] = user.displayName ?: ""
                prefs[PreferencesKeys.USER_PHOTO] = user.photoUrl ?: ""
                prefs[PreferencesKeys.USER_PROVIDER] = user.provider
                prefs[PreferencesKeys.IS_LOGGED_IN] = true
            }
        } catch (_: Exception) {
        }
    }

    suspend fun clearLocalSession() {
        try {
            context.authDataStore.edit { prefs ->
                prefs.clear()
            }
        } catch (_: Exception) {
        }
    }

    suspend fun getCurrentUser(): AuthUser? {
        return firebaseAuth?.currentUser?.toAuthUser()
    }

    fun signUpWithEmail(email: String, pass: String, name: String): Flow<AuthResult> = flow {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            emit(AuthResult.Error("Informe um e-mail válido."))
            return@flow
        }
        if (pass.length < 6) {
            emit(AuthResult.Error("A senha deve ter pelo menos 6 caracteres."))
            return@flow
        }

        try {
            val auth = firebaseAuth
            if (auth == null) {
                emit(AuthResult.Error("Firebase Auth não inicializado."))
                return@flow
            }
            val result = auth.createUserWithEmailAndPassword(trimmedEmail, pass).await()
            val user = result.user
            if (user != null) {
                if (name.isNotBlank()) {
                    val profileUpdates = UserProfileChangeRequest.Builder()
                        .setDisplayName(name.trim())
                        .build()
                    user.updateProfile(profileUpdates).await()
                }
                val authUser = user.toAuthUser(
                    fallbackEmail = trimmedEmail,
                    fallbackName = name.trim().ifBlank { trimmedEmail.substringBefore("@") }
                )
                saveLocalSession(authUser)
                emit(AuthResult.Success(authUser, "Cadastro realizado com sucesso!"))
            } else {
                emit(AuthResult.Error("Não foi possível criar a conta."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-up failed", e)
            emit(AuthResult.Error(parseFirebaseError(e)))
        }
    }

    fun signInWithEmail(email: String, pass: String): Flow<AuthResult> = flow {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            emit(AuthResult.Error("Informe um e-mail válido."))
            return@flow
        }
        if (pass.isBlank()) {
            emit(AuthResult.Error("Informe sua senha."))
            return@flow
        }

        try {
            val auth = firebaseAuth
            if (auth == null) {
                emit(AuthResult.Error("Firebase Auth não inicializado."))
                return@flow
            }
            val result = auth.signInWithEmailAndPassword(trimmedEmail, pass).await()
            val user = result.user
            if (user != null) {
                val authUser = user.toAuthUser(fallbackEmail = trimmedEmail)
                saveLocalSession(authUser)
                emit(AuthResult.Success(authUser, "Login realizado com sucesso!"))
            } else {
                emit(AuthResult.Error("Não foi possível entrar na conta."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-in failed", e)
            emit(AuthResult.Error(parseFirebaseError(e)))
        }
    }

    suspend fun attemptSilentSignIn(activityContext: Context): Boolean {
        val auth = firebaseAuth ?: return false
        if (auth.currentUser != null) return true

        val clientId = try {
            activityContext.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.w(TAG, "default_web_client_id missing for silent sign-in", e)
            return false
        }

        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                auth.currentUser?.let { saveLocalSession(it.toAuthUser()) }
                auth.currentUser != null
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Silent auto sign-in skipped: ${e.message}")
            false
        }
    }

    fun signInWithGoogle(activityContext: Context): Flow<AuthResult> = callbackFlow {
        try {
            val auth = firebaseAuth
            if (auth == null) {
                trySend(AuthResult.Error("Firebase Auth não inicializado."))
                close()
                awaitClose { }
                return@callbackFlow
            }

            val clientId = try {
                activityContext.getString(R.string.default_web_client_id)
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In configuration missing: default_web_client_id not found", e)
                trySend(AuthResult.Error("Configuração do Google Sign-In ausente (default_web_client_id)."))
                close()
                awaitClose { }
                return@callbackFlow
            }

            val credentialManager = CredentialManager.create(activityContext)
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )

            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                if (user != null) {
                    val authUser = user.toAuthUser(
                        fallbackEmail = googleIdTokenCredential.id,
                        fallbackName = googleIdTokenCredential.displayName,
                        fallbackPhoto = googleIdTokenCredential.profilePictureUri?.toString()
                    )
                    saveLocalSession(authUser)
                    trySend(AuthResult.Success(authUser, "Conectado com o Google!"))
                } else {
                    trySend(AuthResult.Error("Não foi possível concluir o login com o Google."))
                }
            } else {
                trySend(AuthResult.Error("Credencial do Google não suportada."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            trySend(AuthResult.Cancelled)
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials available on device: ${e.message}", e)
            trySend(
                AuthResult.Error(
                    "Nenhuma conta Google encontrada neste dispositivo/emulador. Adicione uma conta no Android ou use E-mail e Senha."
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            trySend(AuthResult.Error(parseFirebaseError(e)))
        }
        close()
        awaitClose { }
    }

    fun sendPasswordResetEmail(email: String): Flow<AuthResult> = flow {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            emit(AuthResult.Error("Informe um e-mail válido para redefinição."))
            return@flow
        }

        try {
            val auth = firebaseAuth
            if (auth == null) {
                emit(AuthResult.Error("Firebase Auth não inicializado."))
                return@flow
            }
            auth.sendPasswordResetEmail(trimmedEmail).await()
            emit(
                AuthResult.Success(
                    AuthUser(uid = "", email = trimmedEmail),
                    "Link de recuperação enviado para $trimmedEmail!"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(AuthResult.Error(parseFirebaseError(e)))
        }
    }

    suspend fun signOut() {
        withContext(NonCancellable) {
            try {
                val credentialManager = CredentialManager.create(context)
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                try {
                    firebaseAuth?.signOut()
                } catch (e: Exception) {
                    Log.w(TAG, "Firebase signOut failed: ${e.message}")
                }
                clearLocalSession()
            }
        }
    }

    private fun FirebaseUser.toAuthUser(
        fallbackEmail: String? = null,
        fallbackName: String? = null,
        fallbackPhoto: String? = null
    ): AuthUser {
        val effectiveEmail = email ?: fallbackEmail
        return AuthUser(
            uid = uid,
            email = effectiveEmail,
            displayName = displayName ?: fallbackName ?: effectiveEmail?.substringBefore("@"),
            photoUrl = photoUrl?.toString() ?: fallbackPhoto,
            isEmailVerified = isEmailVerified,
            provider = if (providerData.any { it.providerId == "google.com" }) "google" else "email"
        )
    }

    private fun parseFirebaseError(e: Exception): String {
        val errorCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
        val msg = e.localizedMessage ?: e.message ?: ""
        return when {
            errorCode == "ERROR_EMAIL_ALREADY_IN_USE" ||
                msg.contains("The email address is already in use", ignoreCase = true) ->
                "Este e-mail já está cadastrado. Faça login ou recupere sua senha."

            errorCode == "ERROR_INVALID_EMAIL" ||
                msg.contains("The email address is badly formatted", ignoreCase = true) ->
                "O formato do e-mail é inválido."

            errorCode == "ERROR_OPERATION_NOT_ALLOWED" ||
                msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
                msg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ->
                "O login por e-mail e senha ainda não está ativado no Console do Firebase (Authentication > Sign-in method)."

            errorCode == "ERROR_INVALID_CREDENTIAL" ||
                errorCode == "ERROR_WRONG_PASSWORD" ||
                errorCode == "ERROR_USER_NOT_FOUND" ||
                msg.contains("supplied auth credential is incorrect", ignoreCase = true) ||
                msg.contains("malformed or has expired", ignoreCase = true) ||
                msg.contains("There is no user record", ignoreCase = true) ||
                msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
                msg.contains("password is invalid", ignoreCase = true) ->
                "E-mail ou senha incorretos. Se ainda não possui conta, use a aba Cadastrar."

            errorCode == "ERROR_WEAK_PASSWORD" ||
                msg.contains("Password should be at least", ignoreCase = true) ->
                "A senha deve conter no mínimo 6 caracteres."

            errorCode == "ERROR_TOO_MANY_REQUESTS" ||
                msg.contains("blocked all requests", ignoreCase = true) ->
                "Muitas tentativas seguidas. Aguarde alguns instantes e tente novamente."

            msg.contains("network error", ignoreCase = true) ->
                "Falha de conexão com o servidor. Verifique sua internet."

            else -> msg.ifBlank { "Ocorreu um erro na autenticação." }
        }
    }
}
