# Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `setup.ps1` cannot be loaded … running scripts is disabled | PowerShell execution policy | Run with `powershell -ExecutionPolicy Bypass -File …` |
| Emulators: "Could not spawn `java`" | No JDK on PATH | Install JDK 21 or add Android Studio's `jbr\bin` to PATH |
| Emulators: port 8080 / 9000 in use | Another program | Close it, or change ports in `firebase/firebase.json` (and the web/Kotlin emulator hosts) |
| Web: blank page, `auth/invalid-api-key` | `.env` empty and emulators off | Set `VITE_USE_EMULATORS=true` or fill Firebase config; restart `npm run dev` after editing `.env` |
| Signed in but "Your account isn't set up yet" | No role claim | Use an account from the seed, or create users through the portal / `createSchoolUser`. After `assignRole`, click "Check again" |
| Lists show "You don't have access to this list" | Query missing a rule constraint, or wrong school | Every query must filter `schoolId == <your school>`; check the claim in Emulator UI → Auth |
| Firestore error "The query requires an index" | Index not deployed/built yet | `firebase deploy --only firestore:indexes`, wait for build |
| Phone signs in on emulator but sees no data | Emulators started with a different project ID | `start-dev.ps1 -ProjectId <id in google-services.json>` |
| Android can't reach emulators | Cleartext blocked / wrong host | Debug network security config for `10.0.2.2`; real phone → PC LAN IP and firewall open |
| Live location never appears | Trip gate not open, or RTDB namespace mismatch | Start trip via app (not by editing data). Web emulator URL must use `?ns=<projectId>-default-rtdb` |
| Driver: "Location stopped: Trip is no longer active" | Trip ended elsewhere | Expected; start a new trip |
| Parent: "Location not updating" | Driver offline > 2 min or app killed | Check driver phone; battery optimisation off for the app on Android |
| Map is grey / "For development purposes only" | Missing or unrestricted-mismatch Maps key, billing off | Check key restrictions, enabled APIs, billing |
| Functions: `failed-precondition: Driver has no vehicle/route assignment` | Not assigned | Portal → Buses & routes → Driver assignments |
| Functions emulator: changes not picked up | Not rebuilt | `cd firebase\functions; npm run build` (start-dev.ps1 does this) |
| Gradle: unresolved GitLive references | API differs in your GitLive version | Check GitLive README for that version; call sites are marked in the data layer |
| iOS: `No such module 'Shared'` | Framework has another name | Change `import Shared` to the wizard's framework name |
| iOS: map not shown, "Map not configured" | No `GMS_API_KEY` | Add Secrets.xcconfig and Info.plist entry |
