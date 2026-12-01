package com.aura.kidtrack.domain.model

import kotlinx.serialization.Serializable

/**
 * Parent access is NOT stored on the student. It comes from
 * guardianLinks/{studentId}_{parentUid} with authorizationStatus == APPROVED.
 */
@Serializable
data class Student(
    val id: String = "",
    val schoolId: String = "",
    val name: String = "",
    val className: String = "",
    val section: String = "",
    val routeId: String? = null,
    val stopId: String? = null,
    val status: StudentStatus = StudentStatus.ACTIVE,
)

@Serializable
enum class StudentStatus { ACTIVE, INACTIVE }

@Serializable
data class GuardianLink(
    val schoolId: String = "",
    val studentId: String = "",
    val parentId: String = "",
    val relationship: String = "",
    val authorizationStatus: GuardianLinkStatus = GuardianLinkStatus.PENDING,
)

@Serializable
enum class GuardianLinkStatus { PENDING, APPROVED, REVOKED }
