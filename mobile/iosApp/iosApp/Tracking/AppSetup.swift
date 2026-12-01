import GoogleMaps
import FirebaseCore
import Shared

/// Call once from your App init (before any Compose view is created).
enum AppSetup {
    static func configure() {
        FirebaseApp.configure()
        // Key comes from a git-ignored Secrets.xcconfig → Info.plist "GMS_API_KEY". Restrict it to this bundle ID.
        if let key = Bundle.main.object(forInfoDictionaryKey: "GMS_API_KEY") as? String, !key.isEmpty {
            GMSServices.provideAPIKey(key)
            IosPlatformBridges.shared.mapFactory = GoogleTripMapFactory()
        }
        IosPlatformBridges.shared.locationSource = CoreLocationSource()
        #if DEBUG
        PlatformModule_iosKt.doInitKoinIos(useEmulators: ProcessInfo.processInfo.environment["USE_EMULATORS"] == "1")
        #else
        PlatformModule_iosKt.doInitKoinIos(useEmulators: false)
        #endif
    }
}
