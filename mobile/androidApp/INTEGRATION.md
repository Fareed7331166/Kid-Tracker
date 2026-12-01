# Android integration (merge into the wizard-generated files)

## Gradle (shared/build.gradle.kts)
Add with versions compatible with your generated catalog — do not copy blindly:
```kotlin
commonMain.dependencies {
    implementation(libs.gitlive.firebase.auth)
    implementation(libs.gitlive.firebase.firestore)
    implementation(libs.gitlive.firebase.database)
    implementation(libs.gitlive.firebase.functions)
    implementation(libs.koin.core)
    implementation(libs.koin.compose)                  // koinInject() in shared UI
}
androidMain.dependencies {
    implementation(libs.maps.compose)                 // com.google.maps.android:maps-compose
    implementation(libs.play.services.location)       // com.google.android.gms:play-services-location
    implementation(libs.koin.android)
    implementation(libs.androidx.activity.compose)    // permission launcher
}
```

## AndroidManifest.xml
```xml
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_LOCATION" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<!-- No ACCESS_BACKGROUND_LOCATION: the service starts while the app is visible. -->

<application ...>
    <meta-data android:name="com.google.android.geo.API_KEY" android:value="${MAPS_API_KEY}" />
    <service
        android:name="com.aura.kidtrack.platform.DriverLocationService"
        android:exported="false"
        android:foregroundServiceType="location" />
</application>
```
`MAPS_API_KEY` comes from git-ignored `local.properties` via `manifestPlaceholders` (or the Secrets Gradle plugin). Restrict the key to the package name + SHA-1.

## App entry (androidApp)
```kotlin
class AuraApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoinAndroid(this, useEmulators = BuildConfig.DEBUG && BuildConfig.USE_EMULATORS)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AuraApp() }
    }
}
```
Register `android:name=".AuraApplication"` on `<application>`. For emulator use on a debug build, allow cleartext to `10.0.2.2`
with a debug-only `network_security_config.xml`.

Koin bindings live in `shared/.../core/di/AppModule.kt` and `PlatformModule.android.kt`; no extra setup.
