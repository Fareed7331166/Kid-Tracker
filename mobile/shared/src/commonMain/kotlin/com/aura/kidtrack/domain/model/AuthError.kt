package com.aura.kidtrack.domain.model

/** Stable domain errors; the data layer maps Firebase exceptions into these. */
sealed class AuthError : Exception() {
    data object InvalidCredentials : AuthError()
    data object UserDisabled : AuthError()
    data object Network : AuthError()
    data object TooManyAttempts : AuthError()
    data object NotConfigured : AuthError() // Firebase config missing — never fake a success
    data class Unknown(override val message: String?) : AuthError()
}
