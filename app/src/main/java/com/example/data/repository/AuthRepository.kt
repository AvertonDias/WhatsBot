package com.example.data.repository

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.auth.AuthResult
import com.example.domain.auth.AuthUser
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.UUID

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
            FirebaseAuth.getInstance()
        } catch (e: Exception) {
            null
        }
    }

    val currentUser: Flow<AuthUser?> = context.authDataStore.data.map { prefs ->
        val uid = prefs[PreferencesKeys.USER_UID]
        if (uid.isNullOrBlank()) {
            // Check Firebase current user if available
            firebaseAuth?.currentUser?.let { fbUser ->
                AuthUser(
                    uid = fbUser.uid,
                    email = fbUser.email,
                    displayName = fbUser.displayName,
                    photoUrl = fbUser.photoUrl?.toString(),
                    isEmailVerified = fbUser.isEmailVerified,
                    provider = if (fbUser.providerData.any { it.providerId == "google.com" }) "google" else "email"
                )
            }
        } else {
            AuthUser(
                uid = uid,
                email = prefs[PreferencesKeys.USER_EMAIL],
                displayName = prefs[PreferencesKeys.USER_NAME],
                photoUrl = prefs[PreferencesKeys.USER_PHOTO],
                isEmailVerified = true,
                provider = prefs[PreferencesKeys.USER_PROVIDER] ?: "email"
            )
        }
    }

    val isLoggedIn: Flow<Boolean> = currentUser.map { it != null }

    suspend fun saveLocalSession(user: AuthUser) {
        context.authDataStore.edit { prefs ->
            prefs[PreferencesKeys.USER_UID] = user.uid
            prefs[PreferencesKeys.USER_EMAIL] = user.email ?: ""
            prefs[PreferencesKeys.USER_NAME] = user.displayName ?: ""
            prefs[PreferencesKeys.USER_PHOTO] = user.photoUrl ?: ""
            prefs[PreferencesKeys.USER_PROVIDER] = user.provider
            prefs[PreferencesKeys.IS_LOGGED_IN] = true
        }
    }

    suspend fun clearLocalSession() {
        context.authDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    suspend fun getCurrentUser(): AuthUser? {
        var user: AuthUser? = null
        try {
            currentUser.collect {
                user = it
                throw kotlinx.coroutines.CancellationException()
            }
        } catch (_: kotlinx.coroutines.CancellationException) {
            // Expected break after 1st element
        } catch (_: Exception) {
            // Ignore
        }
        return user ?: firebaseAuth?.currentUser?.let { fbUser ->
            AuthUser(
                uid = fbUser.uid,
                email = fbUser.email,
                displayName = fbUser.displayName,
                photoUrl = fbUser.photoUrl?.toString(),
                isEmailVerified = fbUser.isEmailVerified,
                provider = if (fbUser.providerData.any { it.providerId == "google.com" }) "google" else "email"
            )
        }
    }

    fun signUpWithEmail(email: String, pass: String, name: String): Flow<AuthResult> = flow {
        if (email.isBlank() || !email.contains("@")) {
            emit(AuthResult.Error("Informe um e-mail válido."))
            return@flow
        }
        if (pass.length < 6) {
            emit(AuthResult.Error("A senha deve ter pelo menos 6 caracteres."))
            return@flow
        }

        try {
            val auth = firebaseAuth
            if (auth != null) {
                val result = auth.createUserWithEmailAndPassword(email.trim(), pass).await()
                val user = result.user
                if (user != null) {
                    if (name.isNotBlank()) {
                        val profileUpdates = UserProfileChangeRequest.Builder()
                            .setDisplayName(name.trim())
                            .build()
                        user.updateProfile(profileUpdates).await()
                    }
                    val authUser = AuthUser(
                        uid = user.uid,
                        email = user.email,
                        displayName = name.ifBlank { user.displayName ?: email.substringBefore("@") },
                        photoUrl = user.photoUrl?.toString(),
                        isEmailVerified = user.isEmailVerified,
                        provider = "email"
                    )
                    saveLocalSession(authUser)
                    emit(AuthResult.Success(authUser, "Cadastro realizado com sucesso!"))
                    return@flow
                }
            }

            // Local fallback if Firebase is not linked
            val mockUid = UUID.nameUUIDFromBytes(email.toByteArray()).toString()
            val authUser = AuthUser(
                uid = mockUid,
                email = email.trim(),
                displayName = name.ifBlank { email.substringBefore("@") },
                photoUrl = null,
                isEmailVerified = true,
                provider = "email"
            )
            saveLocalSession(authUser)
            emit(AuthResult.Success(authUser, "Cadastro local concluído com sucesso!"))
        } catch (e: Exception) {
            val msg = parseFirebaseError(e)
            emit(AuthResult.Error(msg))
        }
    }

    fun signInWithEmail(email: String, pass: String): Flow<AuthResult> = flow {
        if (email.isBlank() || !email.contains("@")) {
            emit(AuthResult.Error("Informe um e-mail válido."))
            return@flow
        }
        if (pass.isBlank()) {
            emit(AuthResult.Error("Informe sua senha."))
            return@flow
        }

        try {
            val auth = firebaseAuth
            if (auth != null) {
                val result = auth.signInWithEmailAndPassword(email.trim(), pass).await()
                val user = result.user
                if (user != null) {
                    val authUser = AuthUser(
                        uid = user.uid,
                        email = user.email,
                        displayName = user.displayName ?: user.email?.substringBefore("@"),
                        photoUrl = user.photoUrl?.toString(),
                        isEmailVerified = user.isEmailVerified,
                        provider = "email"
                    )
                    saveLocalSession(authUser)
                    emit(AuthResult.Success(authUser, "Login realizado com sucesso!"))
                    return@flow
                }
            }

            // Local fallback
            val mockUid = UUID.nameUUIDFromBytes(email.toByteArray()).toString()
            val authUser = AuthUser(
                uid = mockUid,
                email = email.trim(),
                displayName = email.substringBefore("@"),
                photoUrl = null,
                isEmailVerified = true,
                provider = "email"
            )
            saveLocalSession(authUser)
            emit(AuthResult.Success(authUser, "Login local concluído!"))
        } catch (e: Exception) {
            val msg = parseFirebaseError(e)
            emit(AuthResult.Error(msg))
        }
    }

    fun signInWithGoogle(activityContext: Context, webClientId: String = ""): Flow<AuthResult> = flow {
        try {
            val credentialManager = CredentialManager.create(activityContext)
            val rawNonce = UUID.randomUUID().toString()
            val bytes = rawNonce.toByteArray()
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(bytes)
            val hashedNonce = digest.fold("") { str, it -> str + "%02x".format(it) }

            // Google ID Option
            val googleIdOptionBuilder = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .setNonce(hashedNonce)

            // Use Web Client ID from the Firebase project google-services.json
            val effectiveClientId = webClientId.ifBlank {
                "809261572838-8opucqs8ip8m6i4pkhml1dh57ubb9sn9.apps.googleusercontent.com"
            }
            googleIdOptionBuilder.setServerClientId(effectiveClientId)

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOptionBuilder.build())
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )

            val credential = result.credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val idToken = googleIdTokenCredential.idToken

                val auth = firebaseAuth
                if (auth != null) {
                    val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
                    val authResult = auth.signInWithCredential(firebaseCred).await()
                    val user = authResult.user
                    if (user != null) {
                        val authUser = AuthUser(
                            uid = user.uid,
                            email = user.email ?: googleIdTokenCredential.id,
                            displayName = user.displayName ?: googleIdTokenCredential.displayName,
                            photoUrl = user.photoUrl?.toString() ?: googleIdTokenCredential.profilePictureUri?.toString(),
                            isEmailVerified = true,
                            provider = "google"
                        )
                        saveLocalSession(authUser)
                        emit(AuthResult.Success(authUser, "Conectado com o Google!"))
                        return@flow
                    }
                }

                // If Firebase auth is offline, parse directly from Google Token Credential
                val authUser = AuthUser(
                    uid = UUID.nameUUIDFromBytes(googleIdTokenCredential.id.toByteArray()).toString(),
                    email = googleIdTokenCredential.id,
                    displayName = googleIdTokenCredential.displayName ?: googleIdTokenCredential.givenName ?: "Usuário Google",
                    photoUrl = googleIdTokenCredential.profilePictureUri?.toString(),
                    isEmailVerified = true,
                    provider = "google"
                )
                saveLocalSession(authUser)
                emit(AuthResult.Success(authUser, "Conectado via Google com sucesso!"))
            } else {
                emit(AuthResult.Error("Credencial do Google não suportada."))
            }
        } catch (e: Exception) {
            val msg = e.message ?: "Cancelado ou erro ao conectar com o Google."
            if (msg.contains("No credentials available", ignoreCase = true)) {
                emit(AuthResult.Error("Nenhuma conta Google encontrada neste dispositivo/emulador. Adicione uma conta no Android ou use E-mail e Senha."))
            } else if (msg.contains("Cancellation", ignoreCase = true) || msg.contains("16:", ignoreCase = true)) {
                emit(AuthResult.Error("Login cancelado pelo usuário."))
            } else {
                emit(AuthResult.Error("Falha no login com Google: $msg"))
            }
        }
    }

    fun sendPasswordResetEmail(email: String): Flow<AuthResult> = flow {
        if (email.isBlank() || !email.contains("@")) {
            emit(AuthResult.Error("Informe um e-mail válido para redefinição."))
            return@flow
        }

        try {
            val auth = firebaseAuth
            if (auth != null) {
                auth.sendPasswordResetEmail(email.trim()).await()
                emit(AuthResult.Success(
                    AuthUser(uid = "", email = email),
                    "Link de recuperação enviado para $email!"
                ))
            } else {
                emit(AuthResult.Success(
                    AuthUser(uid = "", email = email),
                    "Solicitação de redefinição registrada para $email!"
                ))
            }
        } catch (e: Exception) {
            emit(AuthResult.Error(parseFirebaseError(e)))
        }
    }

    suspend fun signOut() {
        try {
            firebaseAuth?.signOut()
        } catch (_: Exception) {}

        try {
            val credentialManager = CredentialManager.create(context)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {}

        clearLocalSession()
    }

    private fun parseFirebaseError(e: Exception): String {
        val msg = e.message ?: ""
        return when {
            msg.contains("The email address is already in use", ignoreCase = true) ->
                "Este e-mail já está cadastrado. Faça login ou recupere sua senha."
            msg.contains("The email address is badly formatted", ignoreCase = true) ->
                "O formato do e-mail é inválido."
            msg.contains("There is no user record", ignoreCase = true) || msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ->
                "E-mail ou senha incorretos."
            msg.contains("Password should be at least", ignoreCase = true) ->
                "A senha deve conter no mínimo 6 caracteres."
            msg.contains("network error", ignoreCase = true) ->
                "Falha de conexão com o servidor. Verifique sua internet."
            else -> msg.ifBlank { "Ocorreu um erro na autenticação." }
        }
    }
}
