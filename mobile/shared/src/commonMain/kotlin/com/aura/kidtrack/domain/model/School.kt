package com.aura.kidtrack.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class School(
    val id: String = "",
    val name: String = "",
    val address: String = "",
    val contactNumber: String = "",
    val status: SchoolStatus = SchoolStatus.ACTIVE,
)

@Serializable
enum class SchoolStatus { ACTIVE, SUSPENDED }
