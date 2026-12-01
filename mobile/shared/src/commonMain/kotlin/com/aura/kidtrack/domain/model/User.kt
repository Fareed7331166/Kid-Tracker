package com.aura.kidtrack.domain.model

import kotlinx.serialization.Serializable

/**
 * Profile data from users/{uid}. Authorization does NOT come from here:
 * role and schoolId are read from ID-token custom claims (see [AuthSession]).
 */
@Serializable
data class User(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val schoolId: String? = null,
    val status: AccountStatus = AccountStatus.ACTIVE,
)

@Serializable
enum class AccountStatus { ACTIVE, SUSPENDED }

/** Signed-in identity as the server sees it (Firebase uid + custom claims). */
data class AuthSession(
    val uid: String,
    val email: String?,
    val role: UserRole?,
    val schoolId: String?,
)
