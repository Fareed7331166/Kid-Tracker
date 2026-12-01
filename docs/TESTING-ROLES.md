# Try every role locally

## 1. Start everything
```powershell
powershell -ExecutionPolicy Bypass -File scripts\setup.ps1       # once
powershell -ExecutionPolicy Bypass -File scripts\start-dev.ps1   # starts emulators, seeds, runs the portal
```
Testing phones too? Use the project ID from `google-services.json`:
`scripts\start-dev.ps1 -ProjectId aura-kid-track-dev` (see SETUP.md part 4).

Emulator UI: http://127.0.0.1:4000 · Portal: http://localhost:5173

## 2. Test accounts (password `Test1234!`)
| Email | Role | Use on |
|---|---|---|
| super@aura.test | SUPER_ADMIN | web |
| admin@aura.test | SCHOOL_ADMIN | web |
| transport@aura.test | TRANSPORT_MANAGER | web |
| staff@aura.test | SCHOOL_STAFF | web (read-only) |
| driver@aura.test | DRIVER | phone — bus LEA-1234, Morning Route A |
| parent@aura.test | PARENT | phone — linked to Ali Khan |
| parent2@aura.test | PARENT | phone — no child linked |

## 3. Mobile against emulators
Android debug build with `USE_EMULATORS=true` (host 10.0.2.2). iOS simulator: scheme env var `USE_EMULATORS=1`.
Maps need real API keys even with emulators.

## 4. Walkthrough
| # | Who | Where | Do | Expect |
|---|---|---|---|---|
| 1 | super@aura.test | web | Schools → add school → create its admin | Setup link shown; new school listed |
| 2 | admin@aura.test | web | People → create a parent and a driver | Setup links; users listed |
| 3 | admin@aura.test | web | Buses & routes → add bus, route, stops; assign driver | Assignment table updates |
| 4 | admin@aura.test | web | Students → add student, set route + stop | Row saved |
| 5 | admin@aura.test | web | Parent links → approve student ↔ parent | Badge "Approved" |
| 6 | transport@aura.test | web | Try Parent links / People forms | Forms hidden; can still edit fleet & student routes |
| 7 | staff@aura.test | web | Open every tab | Read-only everywhere |
| 8 | driver@aura.test | web | Sign in | "Use the Aura Kid Track app" |
| 9 | driver@aura.test | phone | Start trip → allow location | "Sharing location"; bus on web Live map |
| 10 | parent@aura.test | phone | Ali Khan → Track bus | Bus moves, "Live", ETA to Stop 1 |
| 11 | driver@aura.test | phone | Picked up on Ali | Parent card shows "picked up"; notificationEvents doc created |
| 12 | parent2@aura.test | phone | Sign in | "No children are linked" — no bus visible |
| 13 | driver@aura.test | phone | Turn on airplane mode 2+ min | Parent sees "Location not updating", ETA hidden |
| 14 | driver@aura.test | phone | End trip | Location removed; parent sees "No trip right now" |
| 15 | admin@aura.test | web | Revoke Ali's link, parent reopens app | Child disappears |

Rules regression: `cd firebase\tests; npm install; npm run test:emulator` (17 cases).
