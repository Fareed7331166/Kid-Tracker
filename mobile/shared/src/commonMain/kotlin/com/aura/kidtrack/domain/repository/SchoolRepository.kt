package com.aura.kidtrack.domain.repository

import com.aura.kidtrack.domain.model.ActiveTrip
import kotlinx.coroutines.flow.Flow

data class DriverAssignment(
    val driverName: String,
    val schoolId: String,
    val vehicleId: String?,
    val vehicleLabel: String?,
    val routeId: String?,
    val routeName: String?,
    val isActive: Boolean,
)

data class RouteStudent(val id: String, val name: String, val className: String, val stopName: String?)

enum class AttendanceType { PICKED_UP, DROPPED_OFF }

data class AttendanceEvent(val studentId: String, val type: AttendanceType, val epochSeconds: Long?)

data class ChildSummary(val id: String, val schoolId: String, val name: String, val className: String, val section: String)

interface DriverRepository {
    fun assignment(uid: String): Flow<DriverAssignment?>
    fun activeTrip(schoolId: String, uid: String): Flow<ActiveTrip?>
    fun routeStudents(schoolId: String, routeId: String): Flow<List<RouteStudent>>
    fun tripAttendance(schoolId: String, tripId: String, uid: String): Flow<List<AttendanceEvent>>
    suspend fun recordAttendance(tripId: String, studentId: String, type: AttendanceType): Result<Unit>
}

interface ParentRepository {
    fun children(parentUid: String): Flow<List<ChildSummary>>
    fun latestEvent(schoolId: String, studentId: String): Flow<AttendanceEvent?>
}
