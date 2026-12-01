export type Student = {
  schoolId: string; name: string; className: string; section: string; status: "ACTIVE" | "INACTIVE";
  routeId?: string | null; stopId?: string | null; stopName?: string | null; stopLatitude?: number | null; stopLongitude?: number | null;
};
export type AppUser = { name: string; email: string; phone?: string; role: string; schoolId: string | null; status: string };
export type Driver = { schoolId: string; name: string; status: string; assignedVehicleId: string | null; assignedRouteId: string | null };
export type Vehicle = { schoolId: string; registrationNumber: string; capacity: number; driverId: string | null; status: string };
export type Route = { schoolId: string; routeName: string; status: string };
export type Stop = { schoolId: string; routeId: string; name: string; latitude: number; longitude: number; sequence: number };
export type GuardianLink = { schoolId: string; studentId: string; parentId: string; relationship: string; authorizationStatus: "PENDING" | "APPROVED" | "REVOKED" };
export type School = { name: string; address: string; contactNumber: string; status: string; subscriptionPlan: string };
