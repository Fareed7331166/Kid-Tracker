package com.aura.kidtrack.domain.repository

import com.aura.kidtrack.domain.model.AuthSession
import kotlinx.coroutines.flow.Flow

sealed interface AuthState {
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val session: AuthSession) : AuthState
}

interface AuthRepository {
    /** Emits on sign-in/out and when claims are refreshed. */
    val authState: Flow<AuthState>

    suspend fun signIn(email: String, password: String): Result<AuthSession>
    suspend fun sendPasswordReset(email: String): Result<Unit>
    /** Force-refresh the ID token after a role is assigned server-side. */
    suspend fun refreshClaims(): Result<AuthSession>
    suspend fun signOut()
}
