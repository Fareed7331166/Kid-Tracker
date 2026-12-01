package com.aura.kidtrack.domain.model

/** Which app shell an authenticated session may enter. */
enum class RoleShell { PARENT, DRIVER, SCHOOL_ADMIN, TRANSPORT_MANAGER, SCHOOL_STAFF, SUPER_ADMIN, BLOCKED }

fun AuthSession.shell(): RoleShell = when (role) {
    null -> RoleShell.BLOCKED
    UserRole.SUPER_ADMIN -> RoleShell.SUPER_ADMIN
    else -> if (schoolId.isNullOrBlank()) RoleShell.BLOCKED else RoleShell.valueOf(role.name)
}
