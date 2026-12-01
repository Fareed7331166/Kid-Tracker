import CoreLocation
import Shared

/// CoreLocation side of the shared LocationTracker. Started only by the driver flow after startTrip.
/// Needs Info.plist: NSLocationWhenInUseUsageDescription and UIBackgroundModes = [location].
/// When-in-use + allowsBackgroundLocationUpdates keeps updates alive in background (blue pill),
/// matching Android's foreground service without asking for "Always".
final class CoreLocationSource: NSObject, NativeLocationSource, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private var listener: NativeLocationListener?

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = 10
        manager.activityType = .automotiveNavigation
        manager.pausesLocationUpdatesAutomatically = false
    }

    func authorization() -> String {
        switch manager.authorizationStatus {
        case .authorizedAlways: return "ALWAYS"
        case .authorizedWhenInUse: return "WHEN_IN_USE"
        case .denied, .restricted: return "DENIED"
        default: return "NOT_DETERMINED"
        }
    }

    func start(listener: NativeLocationListener) {
        self.listener = listener
        switch manager.authorizationStatus {
        case .notDetermined:
            manager.requestWhenInUseAuthorization() // updates begin in didChangeAuthorization
        case .denied, .restricted:
            listener.onError(message: "Location permission denied")
        default:
            begin()
        }
    }

    func stop() {
        manager.stopUpdatingLocation()
        manager.allowsBackgroundLocationUpdates = false
        manager.showsBackgroundLocationIndicator = false
        listener = nil
    }

    private func begin() {
        manager.allowsBackgroundLocationUpdates = true
        manager.showsBackgroundLocationIndicator = true
        manager.startUpdatingLocation()
    }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        guard listener != nil else { return }
        switch manager.authorizationStatus {
        case .authorizedWhenInUse, .authorizedAlways: begin()
        case .denied, .restricted: listener?.onError(message: "Location permission denied")
        default: break
        }
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        for loc in locations {
            listener?.onFix(
                latitude: loc.coordinate.latitude,
                longitude: loc.coordinate.longitude,
                speedKmh: loc.speed >= 0 ? loc.speed * 3.6 : -1,
                headingDeg: loc.course >= 0 ? loc.course : -1,
                accuracyMeters: loc.horizontalAccuracy >= 0 ? loc.horizontalAccuracy : -1
            )
        }
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        if (error as? CLError)?.code == .denied { listener?.onError(message: "Location permission denied") }
    }
}
