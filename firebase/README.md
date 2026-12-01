# firebase/

Rules, indexes, Functions and rules tests. Nothing here holds secrets.

## Run rules tests (PowerShell)
```powershell
npm install -g firebase-tools
cd firebase\tests
npm install
npm run test:emulator   # starts Firestore + RTDB emulators with a demo project, runs vitest
```
Needs Java 11+ on PATH (emulators are Java).

## Build functions
```powershell
cd firebase\functions
npm install
npm run build
```

## Deploy (dev only, after tests pass)
```powershell
firebase use aura-kid-track-dev
firebase deploy --only firestore:rules,firestore:indexes,database,functions
```
Functions region is `asia-south1` in `functions/src/index.ts` — choose it together with the Firestore/RTDB region and keep them aligned.

## Bootstrap the first Super Admin
No client can grant roles, so set the first claim once with the Admin SDK from a trusted machine
(`setCustomUserClaims(uid, { role: "SUPER_ADMIN" })`), then use `assignRole` for everyone else.
