# iOS integration (Mac + Xcode required)

1. Swift Package Manager: add `GoogleMaps` (Google Maps iOS SDK) and the Firebase products GitLive needs
   (Auth, Firestore, Database, Functions) — versions must match the GitLive release you pin.
2. Add `iosApp/Tracking/*.swift` to the app target. Rename `import Shared` if your framework is named differently.
3. Info.plist:
   - `NSLocationWhenInUseUsageDescription`: "Your location is shared with the school and parents only while a trip is in progress."
   - `UIBackgroundModes`: `location`
   - `GMS_API_KEY`: `$(GMS_API_KEY)` from a git-ignored `Secrets.xcconfig`. Restrict the key to the bundle ID.
4. In your `App.init()` call `AppSetup.configure()` (replaces the bare `FirebaseApp.configure()`).
5. Koin (iosMain): same bindings as Android, with `IosLocationTracker()` and
   `IosTripServiceLauncher(get(), CoroutineScope(SupervisorJob() + Dispatchers.Main))`.
6. App Store review will ask why background location is used — answer: driver-only, during an active school trip.
