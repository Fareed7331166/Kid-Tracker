# Full setup from zero

Follow in order. Parts 1–3 are enough for the web portal on emulators; parts 4–8 add a real Firebase project and the phones.

- [1. Install tools](#1-install-tools)
- [2. Get the code](#2-get-the-code)
- [3. Run backend + web on emulators](#3-run-backend--web-on-emulators)
- [4. Create the Firebase dev project](#4-create-the-firebase-dev-project)
- [5. Google Maps API keys](#5-google-maps-api-keys)
- [6. Generate the KMP project and add this code](#6-generate-the-kmp-project-and-add-this-code)
- [7. Run the Android app](#7-run-the-android-app)
- [8. Run the iOS app (Mac only)](#8-run-the-ios-app-mac-only)
- [9. Deploy backend to the dev project](#9-deploy-backend-to-the-dev-project)

---

## 1. Install tools

| Tool | Version | Check |
|---|---|---|
| Node.js | 20 or 22 LTS | `node --version` |
| JDK | 21 (Android Studio's bundled JBR is fine) | `java -version` |
| Git | any | `git --version` |
| Firebase CLI | latest | `firebase --version` (setup.ps1 installs it) |
| Android Studio | latest stable, with the **Kotlin Multiplatform** plugin | — |
| Xcode (iOS only, Mac) | latest stable | — |

Windows: if `java` isn't found, add Android Studio's JBR to PATH, e.g.
`C:\Program Files\Android\Android Studio\jbr\bin`, and set `JAVA_HOME` to the `jbr` folder.

Windows can build Android, the web portal and the backend. iOS builds need a Mac with Xcode.

## 2. Get the code

```powershell
git clone <your-repo-url> aura-kid-track
cd aura-kid-track
powershell -ExecutionPolicy Bypass -File scripts\setup.ps1
```

`setup.ps1` checks the tools, installs the Firebase CLI, runs `npm install` in every Node folder, builds the Functions and creates `web-admin\.env` in emulator mode.

## 3. Run backend + web on emulators

```powershell
powershell -ExecutionPolicy Bypass -File scripts\start-dev.ps1
```

This opens the emulators in a second window, seeds a demo school with one account per role, then starts the portal.

- Portal: http://localhost:5173
- Emulator UI (users, claims, data, live locations): http://127.0.0.1:4000
- All test passwords: `Test1234!` — accounts listed in [TESTING-ROLES.md](TESTING-ROLES.md)

The live map needs `VITE_GOOGLE_MAPS_API_KEY` in `web-admin\.env` (part 5). Everything else works without it.

Stop with Ctrl+C in both windows. Emulator data is wiped on stop; `start-dev.ps1` seeds again next time.

Run the security-rules tests any time:
```powershell
cd firebase\tests
npm run test:emulator
```

## 4. Create the Firebase dev project

1. https://console.firebase.google.com → **Add project** → name `aura-kid-track-dev` (note the final project ID).
2. **Upgrade to Blaze** (pay-as-you-go). Cloud Functions require it. Set a budget alert at a small amount in Google Cloud Billing.
3. **Authentication** → Get started → enable **Email/Password**.
4. **Firestore Database** → Create → production mode → choose a region. Pick one close to your users and use the same area for everything below.
5. **Realtime Database** → Create → locked mode → same area.
6. **Project settings → Your apps**:
   - Android app, package `com.aura.kidtrack` → download `google-services.json` → put in `mobile/androidApp/`.
     Add your debug SHA-1 (`.\gradlew.bat signingReport` in `mobile`).
   - iOS app, bundle ID `com.aura.kidtrack` → download `GoogleService-Info.plist` → add to the Xcode app target.
   - Web app → copy the config values into `web-admin\.env`:

```ini
VITE_FIREBASE_API_KEY=...
VITE_FIREBASE_AUTH_DOMAIN=aura-kid-track-dev.firebaseapp.com
VITE_FIREBASE_PROJECT_ID=aura-kid-track-dev
VITE_FIREBASE_STORAGE_BUCKET=...
VITE_FIREBASE_MESSAGING_SENDER_ID=...
VITE_FIREBASE_APP_ID=...
VITE_FIREBASE_DATABASE_URL=https://aura-kid-track-dev-default-rtdb.<region>.firebasedatabase.app
VITE_FIREBASE_FUNCTIONS_REGION=asia-south1
VITE_USE_EMULATORS=false
```

7. Point the CLI at it: edit `firebase/.firebaserc` → `"default": "aura-kid-track-dev"`, then `firebase login`.
8. **Functions region**: `asia-south1` is set in `firebase/functions/src/index.ts`, `web-admin/.env` and the Kotlin data layer (`FirebaseTrackingRepository.kt`, `FirebaseSchoolRepository.kt`, `Emulators.kt`). If you choose another region, change all of them.

Firebase client config (google-services.json, plist, web keys) is not secret, but the repo's `.gitignore` leaves the decision to you. **Never** commit service-account / Admin SDK keys.

### Testing the phones against emulators
Emulator data is per project ID. Phones use the ID inside `google-services.json`, so start the emulators with the same ID:
```powershell
powershell -ExecutionPolicy Bypass -File scripts\start-dev.ps1 -ProjectId aura-kid-track-dev
```
and set `VITE_FIREBASE_PROJECT_ID=aura-kid-track-dev` + `VITE_USE_EMULATORS=true` in `web-admin\.env`.

## 5. Google Maps API keys

Google Cloud Console (same project) → **APIs & Services**:

1. Enable **Maps SDK for Android**, **Maps SDK for iOS**, **Maps JavaScript API**.
2. Create three keys and restrict each:

| Key | Restriction | Goes in |
|---|---|---|
| Android | Android apps: `com.aura.kidtrack` + SHA-1 | `mobile/local.properties` → `MAPS_API_KEY=...` |
| iOS | iOS apps: `com.aura.kidtrack` | `mobile/iosApp/Secrets.xcconfig` → `GMS_API_KEY = ...` |
| Web | HTTP referrers: `http://localhost:5173/*` + your portal domain | `web-admin\.env` → `VITE_GOOGLE_MAPS_API_KEY=...` |

3. For the web map, create a **Map ID** (Map Management → JavaScript, vector) and set `VITE_GOOGLE_MAP_ID`. `DEMO_MAP_ID` works on localhost.
4. Set quotas and a billing alert.

`local.properties`, `Secrets.xcconfig` and `.env` are git-ignored.

## 6. Generate the KMP project and add this code

The repo contains the shared Kotlin, Android and Swift source, but not the Gradle/Xcode project files — those must come from the Kotlin Multiplatform wizard so the toolchain versions match each other.

### 6.1 Generate
Android Studio → **New Project → Kotlin Multiplatform**:
- Name `AuraKidTrack`, package `com.aura.kidtrack`
- Location: a temporary folder (e.g. `C:\dev\kmp-temp`)
- Targets: Android + iOS, **Share UI** (Compose Multiplatform)

Then copy the generated `gradle/`, `gradlew*`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `composeApp`/`shared` build files, `androidApp`/`iosApp` project files into `aura-kid-track/mobile/`, **without overwriting** the `.kt`/`.swift` files from this repo.

If the wizard names the shared module `composeApp`, either rename it to `shared` or move `mobile/shared/src/*` into `composeApp/src/`.

### 6.2 Dependencies
Add to `mobile/gradle/libs.versions.toml`. These versions are a known-good starting point; accept newer ones Android Studio suggests if the project still builds.

```toml
[versions]
gitlive = "2.1.0"
koin = "4.0.0"
mapsCompose = "6.2.1"
playServicesLocation = "21.3.0"
activityCompose = "1.9.3"

[libraries]
gitlive-firebase-auth = { module = "dev.gitlive:firebase-auth", version.ref = "gitlive" }
gitlive-firebase-firestore = { module = "dev.gitlive:firebase-firestore", version.ref = "gitlive" }
gitlive-firebase-database = { module = "dev.gitlive:firebase-database", version.ref = "gitlive" }
gitlive-firebase-functions = { module = "dev.gitlive:firebase-functions", version.ref = "gitlive" }
koin-core = { module = "io.insert-koin:koin-core", version.ref = "koin" }
koin-compose = { module = "io.insert-koin:koin-compose", version.ref = "koin" }
koin-android = { module = "io.insert-koin:koin-android", version.ref = "koin" }
maps-compose = { module = "com.google.maps.android:maps-compose", version.ref = "mapsCompose" }
play-services-location = { module = "com.google.android.gms:play-services-location", version.ref = "playServicesLocation" }
androidx-activity-compose = { module = "androidx.activity:activity-compose", version.ref = "activityCompose" }

[plugins]
# use the same version as the wizard's kotlin version
kotlinSerialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
googleServices = { id = "com.google.gms.google-services", version = "4.4.2" }
```

`shared/build.gradle.kts`:
```kotlin
plugins {
    // keep the wizard's plugins, add:
    alias(libs.plugins.kotlinSerialization)
}
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.gitlive.firebase.auth)
            implementation(libs.gitlive.firebase.firestore)
            implementation(libs.gitlive.firebase.database)
            implementation(libs.gitlive.firebase.functions)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            // kotlinx-coroutines and kotlinx-serialization-core if the wizard didn't add them
        }
        androidMain.dependencies {
            implementation(libs.maps.compose)
            implementation(libs.play.services.location)
            implementation(libs.koin.android)
            implementation(libs.androidx.activity.compose)
        }
    }
}
```

Root `build.gradle.kts`: `alias(libs.plugins.googleServices) apply false`.
Android app module: `alias(libs.plugins.googleServices)`.

GitLive notes: the data-layer files say which call sites to re-check against your pinned GitLive version (`where { }` builder, `ServerValue.TIMESTAMP`, `idTokenChanged`, `getIdTokenResult`). If Gradle reports unresolved references there, check GitLive's README for that version.

### 6.3 Android app wiring
Follow [mobile/androidApp/INTEGRATION.md](../mobile/androidApp/INTEGRATION.md): permissions, foreground service, Maps key placeholder, `AuraApplication`, `MainActivity { AuraApp() }`.

### 6.4 Build
```powershell
cd mobile
.\gradlew.bat :shared:allTests
.\gradlew.bat :androidApp:assembleDebug
```
(Use the module names your wizard generated.)

## 7. Run the Android app

1. Android Studio → select `androidApp` → run on an emulator with Google Play, or a phone.
2. Need an account: either use the emulators (part 4 "Testing the phones against emulators", debug build with `USE_EMULATORS=true`), or create real accounts in the dev project (part 9).
3. Driver: sign in as a driver → Start trip → allow precise location and notifications.
   In the Android emulator, use **Extended controls → Location → Routes** to simulate driving.
4. Parent: sign in as a linked parent on a second emulator or phone → Track bus.

## 8. Run the iOS app (Mac only)

Follow [mobile/iosApp/INTEGRATION.md](../mobile/iosApp/INTEGRATION.md). In short:
1. Open `mobile/iosApp/iosApp.xcodeproj`.
2. **File → Add Package Dependencies**: `https://github.com/googlemaps/ios-maps-sdk` (GoogleMaps) and `https://github.com/firebase/firebase-ios-sdk` (FirebaseAuth, FirebaseFirestore, FirebaseDatabase, FirebaseFunctions — match GitLive's required Firebase version).
3. Add `GoogleService-Info.plist` and the `iosApp/Tracking/*.swift` files to the target. `iOSApp.swift` and `ContentView.swift` in this repo replace the generated ones.
4. Info.plist: `NSLocationWhenInUseUsageDescription`, `UIBackgroundModes` = `location`, `GMS_API_KEY` = `$(GMS_API_KEY)`.
5. Signing & Capabilities: your team; add **Background Modes → Location updates**.
6. Run on a simulator. Emulators: Edit Scheme → Run → Environment Variables → `USE_EMULATORS` = `1`.
   Simulate driving: **Features → Location → Freeway Drive**.

## 9. Deploy backend to the dev project

```powershell
cd firebase
firebase use aura-kid-track-dev
firebase deploy --only firestore:rules,firestore:indexes,database,functions
```

Make yourself platform admin (one time). First create your user: Firebase console → Authentication → Add user. Then, with a service-account key stored **outside** the repo:
```powershell
$env:GOOGLE_APPLICATION_CREDENTIALS="C:\keys\aura-dev-admin.json"
cd firebase\scripts
node bootstrap-super-admin.mjs you@example.com aura-kid-track-dev
```
Sign in to the portal (with `VITE_USE_EMULATORS=false`) → **Schools** → add a school → create its admin → that admin creates everyone else.

Index builds can take a few minutes after deploy; queries fail with "requires an index" until they finish.

More: [DEPLOYMENT.md](DEPLOYMENT.md) · problems: [TROUBLESHOOTING.md](TROUBLESHOOTING.md)
