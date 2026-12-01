package com.aura.kidtrack.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class UserRole {
    SUPER_ADMIN,
    SCHOOL_ADMIN,
    TRANSPORT_MANAGER,
    DRIVER,
    PARENT,
    SCHOOL_STAFF;

    companion object {
        /** Unknown/missing claim → null, so the app routes to a blocked screen instead of defaulting to PARENT. */
        fun fromClaim(value: String?): UserRole? = entries.firstOrNull { it.name == value }
    }
}
