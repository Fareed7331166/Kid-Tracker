package com.aura.kidtrack.data.repository

import com.aura.kidtrack.domain.model.ActiveTrip
import com.aura.kidtrack.domain.repository.AttendanceEvent
import com.aura.kidtrack.domain.repository.AttendanceType
import com.aura.kidtrack.domain.repository.ChildSummary
import com.aura.kidtrack.domain.repository.DriverAssignment
import com.aura.kidtrack.domain.repository.DriverRepository
import com.aura.kidtrack.domain.repository.ParentRepository
import com.aura.kidtrack.domain.repository.RouteStudent
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.Direction
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.Timestamp
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.functions.FirebaseFunctions
import dev.gitlive.firebase.functions.functions
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

// Every query below carries the constraints the security rules need to prove access
// (e.g. schoolId == my tenant). Removing one makes the query fail with permission-denied.

@Serializable private data class DriverDto(
    val schoolId: String = "", val name: String = "", val status: String = "",
    val assignedVehicleId: String? = null, val assignedRouteId: String? = null,
)
@Serializable private data class VehicleDto(val registrationNumber: String = "")
@Serializable private data class RouteDto(val routeName: String = "")
@Serializable private data class TripDto(val schoolId: String = "", val vehicleId: String = "", val routeId: String = "", val driverId: String = "")
@Serializable private data class StudentDto(
    val schoolId: String = "", val name: String = "", val className: String = "", val section: String = "", val stopName: String? = null,
)
@Serializable private data class AttendanceDto(val studentId: String = "", val eventType: String = "", val eventTime: Timestamp? = null)
@Serializable private data class LinkDto(val studentId: String = "")

private fun AttendanceDto.toDomain() = AttendanceEvent(
    studentId, if (eventType == "DROPPED_OFF") AttendanceType.DROPPED_OFF else AttendanceType.PICKED_UP, eventTime?.seconds,
)

@OptIn(ExperimentalCoroutinesApi::class)
class FirebaseDriverRepository(
    private val firestore: FirebaseFirestore = Firebase.firestore,
    private val functions: FirebaseFunctions = Firebase.functions("asia-south1"),
) : DriverRepository {

    override fun assignment(uid: String): Flow<DriverAssignment?> =
        firestore.document("drivers/$uid").snapshots.flatMapLatest { snap ->
            if (!snap.exists) return@flatMapLatest flowOf(null)
            val d = snap.data<DriverDto>()
            val vehicle = d.assignedVehicleId?.let { id -> firestore.document("vehicles/$id").snapshots.map { it.data<VehicleDto>().registrationNumber } } ?: flowOf(null)
            val route = d.assignedRouteId?.let { id -> firestore.document("routes/$id").snapshots.map { it.data<RouteDto>().routeName } } ?: flowOf(null)
            combine(vehicle, route) { v, r ->
                DriverAssignment(d.name, d.schoolId, d.assignedVehicleId, v, d.assignedRouteId, r, d.status == "ACTIVE")
            }
        }

    override fun activeTrip(schoolId: String, uid: String): Flow<ActiveTrip?> =
        firestore.collection("trips")
            .where { "schoolId" equalTo schoolId }
            .where { "driverId" equalTo uid }
            .where { "tripStatus" equalTo "ACTIVE" }
            .snapshots.map { qs ->
                qs.documents.firstOrNull()?.let { d -> d.data<TripDto>().let { ActiveTrip(d.id, it.schoolId, it.vehicleId, it.routeId, it.driverId) } }
            }

    override fun routeStudents(schoolId: String, routeId: String): Flow<List<RouteStudent>> =
        firestore.collection("students")
            .where { "schoolId" equalTo schoolId }
            .where { "routeId" equalTo routeId }
            .where { "status" equalTo "ACTIVE" }
            .snapshots.map { qs ->
                qs.documents.map { d -> d.data<StudentDto>().let { RouteStudent(d.id, it.name, it.className, it.stopName) } }
                    .sortedWith(compareBy({ it.stopName ?: "" }, { it.name }))
            }

    override fun tripAttendance(schoolId: String, tripId: String, uid: String): Flow<List<AttendanceEvent>> =
        firestore.collection("attendance")
            .where { "schoolId" equalTo schoolId }
            .where { "tripId" equalTo tripId }
            .where { "recordedBy" equalTo uid }
            .snapshots.map { qs -> qs.documents.map { it.data<AttendanceDto>().toDomain() } }

    override suspend fun recordAttendance(tripId: String, studentId: String, type: AttendanceType): Result<Unit> = runCatching {
        functions.httpsCallable("recordAttendance")
            .invoke(mapOf("tripId" to tripId, "studentId" to studentId, "eventType" to type.name))
        Unit
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class FirebaseParentRepository(
    private val firestore: FirebaseFirestore = Firebase.firestore,
) : ParentRepository {

    override fun children(parentUid: String): Flow<List<ChildSummary>> =
        firestore.collection("guardianLinks")
            .where { "parentId" equalTo parentUid }
            .where { "authorizationStatus" equalTo "APPROVED" }
            .snapshots
            .flatMapLatest { qs ->
                val ids = qs.documents.map { it.data<LinkDto>().studentId }.distinct()
                if (ids.isEmpty()) return@flatMapLatest flowOf(emptyList())
                combine(ids.map { id ->
                    firestore.document("students/$id").snapshots.map { s ->
                        if (!s.exists) null else s.data<StudentDto>().let { ChildSummary(id, it.schoolId, it.name, it.className, it.section) }
                    }
                }) { arr -> arr.filterNotNull().sortedBy { it.name } }
            }

    override fun latestEvent(schoolId: String, studentId: String): Flow<AttendanceEvent?> =
        firestore.collection("attendance")
            .where { "schoolId" equalTo schoolId }
            .where { "studentId" equalTo studentId }
            .orderBy("eventTime", Direction.DESCENDING)
            .limit(1)
            .snapshots.map { qs -> qs.documents.firstOrNull()?.data<AttendanceDto>()?.toDomain() }
}
