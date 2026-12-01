# Aura Kid Track

**Know. Track. Feel Safe.** — school transport and child-safety platform.
Parents see their child's bus live, drivers run trips and record pickups, schools manage everything from a web portal.

| App | Who | Tech |
|---|---|---|
| Mobile (Android + iOS) | Parents, drivers | Kotlin Multiplatform + Compose Multiplatform, native Google Maps & GPS per OS |
| Web portal | School admin, transport manager, staff, platform admin | React + TypeScript + Vite |
| Backend | — | Firebase Auth, Firestore, Realtime Database, Cloud Functions (TypeScript) |

## Quick start — web portal + backend on your PC (≈10 min, no Firebase account needed)

Windows PowerShell, from the repo root. Needs Node.js 20/22, JDK 21, Git.

```powershell
powershell -ExecutionPolicy Bypass -File scripts\setup.ps1      # once
powershell -ExecutionPolicy Bypass -File scripts\start-dev.ps1  # every time
```

Open http://localhost:5173 and sign in as `admin@aura.test` / `Test1234!`.
Every role has a test account — see [docs/TESTING-ROLES.md](docs/TESTING-ROLES.md).

The mobile apps need a real Firebase dev project for their config files: follow [docs/SETUP.md](docs/SETUP.md).

## Documentation

| Read this | When |
|---|---|
| [docs/SETUP.md](docs/SETUP.md) | Full setup from zero: tools, KMP project, Firebase project, keys, Android, iOS, web |
| [docs/TESTING-ROLES.md](docs/TESTING-ROLES.md) | Test accounts and a step-by-step check of every role |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | How the pieces fit, key decisions |
| [docs/DATABASE.md](docs/DATABASE.md) | Every collection, field and index |
| [docs/RBAC.md](docs/RBAC.md) | Who can read/write what, and why |
| [docs/API.md](docs/API.md) | Cloud Functions reference |
| [docs/TRACKING.md](docs/TRACKING.md) | Live trip flow and Android/iOS/web parity |
| [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) | Deploying to dev/staging/production + launch checklist |
| [docs/TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md) | Common errors and fixes |

## Repository layout

```
aura-kid-track/
  mobile/
    shared/src/commonMain/…/kidtrack/   shared Kotlin: domain, data, features, UI
    shared/src/androidMain/             Android map, GPS, foreground service, permissions
    shared/src/iosMain/                 iOS bridges (Swift implements them)
    shared/src/commonTest/              shared tests
    androidApp/INTEGRATION.md           what to add to the wizard-generated Android app
    iosApp/iosApp/                      Swift: Google Maps, CoreLocation, app entry
  web-admin/                            React school portal
  firebase/
    firestore.rules  database.rules.json  firestore.indexes.json  firebase.json
    functions/                          Cloud Functions (TypeScript)
    tests/                              security-rules tests (emulator)
    scripts/                            seed-emulator.mjs, bootstrap-super-admin.mjs
  scripts/                              setup.ps1, start-dev.ps1
  docs/
```

## Status (Milestone 1)

| Area | State |
|---|---|
| Sign-in and role routing (mobile + web) | Built |
| Driver: start/end trip, live GPS, pickup/drop-off | Built |
| Parent: children, live bus, ETA, latest activity | Built |
| School portal: people, students, buses, routes, stops, assignments, parent links, live map | Built |
| Platform admin: schools and first school admin | Built |
| Security rules + 17 rules tests | Built |
| Push notifications (FCM) | Not yet — events are stored in `notificationEvents` |
| Road-based ETA, trip history, reports | Later milestones |

Verified so far: web portal type-checks, tests pass, production build succeeds; Cloud Functions type-check; shared tracking logic tests pass.
Not yet compiled: Kotlin/Compose and Swift (need the generated KMP project — see SETUP).
