package com.aura.kidtrack.data.repository

import com.aura.kidtrack.domain.model.AuthError
import com.aura.kidtrack.domain.model.AuthSession
import com.aura.kidtrack.domain.model.UserRole
import com.aura.kidtrack.domain.repository.AuthRepository
import com.aura.kidtrack.domain.repository.AuthState
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.FirebaseNetworkException
import dev.gitlive.firebase.FirebaseTooManyRequestsException
import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.auth.FirebaseAuthInvalidCredentialsException
import dev.gitlive.firebase.auth.FirebaseAuthInvalidUserException
import dev.gitlive.firebase.auth.FirebaseUser
import dev.gitlive.firebase.auth.auth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * Role/tenant come from ID-token custom claims, never from a Firestore profile.
 * NOTE: GitLive 2.x API (idTokenChanged, getIdTokenResult().claims). Re-check on version pin.
 */
class FirebaseAuthRepository(
    private val authProvider: () -> FirebaseAuth = { Firebase.auth },
) : AuthRepository {

    private val refreshed = MutableStateFlow(0)

    override val authState: Flow<AuthState> =
        combine(authOrNull()?.idTokenChanged ?: kotlinx.coroutines.flow.flowOf(null), refreshed) { user, _ -> user }
            .map { user -> if (user == null) AuthState.SignedOut else AuthState.SignedIn(user.toSession(false)) }
            .onStart { emit(AuthState.Loading) }

    override suspend fun signIn(email: String, password: String): Result<AuthSession> = guarded {
        val auth = authOrNull() ?: throw AuthError.NotConfigured
        val user = auth.signInWithEmailAndPassword(email.trim(), password).user ?: throw AuthError.InvalidCredentials
        user.toSession(forceRefresh = true)
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> = guarded {
        (authOrNull() ?: throw AuthError.NotConfigured).sendPasswordResetEmail(email.trim())
    }

    override suspend fun refreshClaims(): Result<AuthSession> = guarded {
        val user = authOrNull()?.currentUser ?: throw AuthError.InvalidCredentials
        user.toSession(forceRefresh = true).also { refreshed.value++ }
    }

    override suspend fun signOut() { authOrNull()?.signOut() }

    private suspend fun FirebaseUser.toSession(forceRefresh: Boolean): AuthSession {
        val claims = getIdTokenResult(forceRefresh).claims
        return AuthSession(
            uid = uid,
            email = email,
            role = UserRole.fromClaim(claims["role"] as? String),
            schoolId = claims["schoolId"] as? String,
        )
    }

    /** Firebase not configured (no google-services.json / plist) → NotConfigured, never a fake login. */
    private fun authOrNull(): FirebaseAuth? = try { authProvider() } catch (_: Throwable) { null }

    private suspend fun <T> guarded(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: AuthError) {
        Result.failure(e)
    } catch (e: FirebaseAuthInvalidCredentialsException) {
        Result.failure(AuthError.InvalidCredentials)
    } catch (e: FirebaseAuthInvalidUserException) {
        // Disabled and deleted accounts land here; don't reveal which.
        Result.failure(if (e.message?.contains("disabled", true) == true) AuthError.UserDisabled else AuthError.InvalidCredentials)
    } catch (e: FirebaseNetworkException) {
        Result.failure(AuthError.Network)
    } catch (e: FirebaseTooManyRequestsException) {
        Result.failure(AuthError.TooManyAttempts)
    } catch (e: Throwable) {
        Result.failure(AuthError.Unknown(e.message))
    }
}
