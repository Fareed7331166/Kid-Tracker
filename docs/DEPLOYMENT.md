# Deployment

## Environments
Use three Firebase projects: `aura-kid-track-dev`, `aura-kid-track-staging`, `aura-kid-track-prod`. Each has its own app registrations, Maps keys and `.env`. Never point a dev build at prod.

```powershell
cd firebase
firebase use --add            # add aliases dev / staging / prod
firebase use dev
```

## Deploy order
```powershell
cd firebase\tests;  npm run test:emulator          # rules must pass first
cd ..\functions;    npm run build
cd ..
firebase deploy --only firestore:indexes            # wait until built (console → Indexes)
firebase deploy --only firestore:rules,database
firebase deploy --only functions
```

Web portal (Firebase Hosting, optional):
```powershell
cd web-admin
npm run build                                       # outputs dist/
firebase init hosting                               # public dir: web-admin/dist, single-page app: yes
firebase deploy --only hosting
```
Add the hosting domain to the web Maps key's referrer list and to Auth → Settings → Authorized domains.

Mobile: build release from Android Studio / Xcode with that environment's config files.

## Rollback
- Rules: Firebase console → Firestore/Realtime Database → Rules → history → publish previous version.
- Functions: redeploy the previous git tag (`git checkout <tag>` then deploy functions).
- Web: `firebase hosting:rollback`.

## Production checklist
- [ ] Rules tests pass; no test-mode rules anywhere
- [ ] App Check enabled (Play Integrity, App Attest, reCAPTCHA Enterprise) and enforced for Firestore, RTDB, Functions
- [ ] Maps keys restricted, quotas and billing alerts set
- [ ] Functions region = Firestore/RTDB region area; data-residency reviewed
- [ ] Retention clean-up for trips/attendance/notificationEvents
- [ ] FCM push + APNs key configured
- [ ] Privacy policy, guardian consent text, Play "background location" & App Store location justification
- [ ] Crashlytics with personal data excluded
- [ ] Super admin accounts limited; service-account keys not on developer laptops
