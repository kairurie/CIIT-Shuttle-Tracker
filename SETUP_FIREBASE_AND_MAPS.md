# Setup: Firebase, Google Authenticator (TOTP), Maps

The app has **no demo mode**. Without `app/google-services.json` it shows an "App not configured" screen.
Plan for about 45 minutes the first time.

---

## A. Firebase project (about 10 min)
1. Go to console.firebase.google.com and choose **Add project**. Name it "CIIT Shuttle Tracker" (Analytics off is fine).
2. **Project overview → Add app → Android**. Package `ph.edu.ciit.shuttletracker`. Add your debug SHA-1 (in Android Studio: Gradle panel → app → Tasks → android → `signingReport`). Register the app.
3. Download `google-services.json` and put it in `app/`, next to `app/build.gradle.kts`. It's in `.gitignore`; remove that line if you want it in your repo.
4. **Build → Authentication → Get started → Sign-in method → Email/Password → Enable**.
   - **Settings → Authorized domains**: keep the defaults.
   - **Templates → Email address verification**: optionally change the sender name to "CIIT Shuttle Tracker".
5. **Build → Realtime Database → Create database**. Pick **Singapore (asia-southeast1)** and start in **locked mode**.
   Open the **Rules** tab, paste all of `firebase/database.rules.json`, and click **Publish**.
6. (Optional) Upload the timetable so you can edit it without an app update; see step D2. The app also has the same timetable built in.

## B. Google Authenticator (TOTP two-step verification)

### B1. What the upgrade involves (checked against the Firebase docs)
- TOTP MFA needs **Firebase Authentication with Identity Platform**. In the console: **Authentication → Settings → "Upgrade to Firebase Authentication with Identity Platform"**.
- That upgrade needs the **Blaze (pay-as-you-go) plan**, which means linking a billing account.
- **Cost at pilot scale: expected ₱0.** Identity Platform's no-cost tier covers tens of thousands of monthly active users for email/password sign-in (50,000 MAU at the time of writing; check the current Identity Platform pricing page). TOTP codes are free; only SMS MFA is billed per message, and this app doesn't use SMS.
  - On Blaze, the Realtime Database free quota (1 GB stored, 10 GB/month downloaded) still applies, and a few hundred users stay far below it.
  - Set a **budget alert** (Google Cloud console → Billing → Budgets & alerts, for example ₱100/month) so nothing surprises you.
- The upgrade **can't be undone**. Everything else in the app (Realtime Database, foreground services) needs no Cloud Functions.
- Android: TOTP needs the Firebase Auth SDK **22.1.0 or newer**. This project uses BoM 33.5.1, which ships Auth 23.x, so no bump was needed.
- A user's **email must be verified before enrolling**; the app enforces this. Enrolling may also need a **recent login**; the app enrolls right after the password step, so this is normally satisfied.

### B2. Turn TOTP on (one time)
The console has no TOTP switch, so use the Admin SDK script:
```powershell
cd tools
npm install
```
Then, in the Firebase console, go to **Project settings → Service accounts → Generate new private key** and save the file as `tools/service-account.json`. **Never commit this file**; it's in `.gitignore`.
```powershell
node admin.js enable-totp
```
<details><summary>Alternative: REST call</summary>

```powershell
$token = gcloud auth print-access-token
curl.exe -X PATCH "https://identitytoolkit.googleapis.com/admin/v2/projects/YOUR_PROJECT_ID/config?updateMask=mfa" `
  -H "Authorization: Bearer $token" -H "Content-Type: application/json" `
  -d '{\"mfa\":{\"providerConfigs\":[{\"state\":\"ENABLED\",\"totpProviderConfig\":{\"adjacentIntervals\":5}}]}}'
```
</details>

### B3. How the login works in the app
1. Email + password.
2. If the email isn't verified: the "Verify your school email" screen (resend button, "I've verified" button).
3. If no authenticator is enrolled: the **"Set up Google Authenticator"** screen. It shows a QR code, the setup key (with a Copy button) and an "Open in authenticator app" button. The user confirms with a 6-digit code. Screenshots are blocked on this screen.
4. After enrolling, the app signs in once more and asks for the code, so the session token carries the second factor.
5. Every later login: password, then the 6-digit code. The role (driver or student) is read after that.

### B4. Lost phone / recovery (admin)
Firebase TOTP has no backup codes. To recover an account, the admin runs:
```powershell
node admin.js reset-2fa student@ciit.edu.ph
```
This removes the user's factors and signs them out everywhere. At the next login they're asked to set up the authenticator again. Confirm the person's identity first; the app's "Lost your authenticator?" sheet tells users to contact you.

### B5. Second-factor claim in the database rules
The rules require `auth.token.firebase.sign_in_second_factor != null`. This field is in the Firebase ID token (`firebase.sign_in_second_factor = "totp"`); the app checks it on Android with `GetTokenResult.getSignInSecondFactor()`. Firestore's rules docs list this claim, but I could not find official Realtime Database docs that list it, so **check it with TESTING.md scenario 12**.
**Fallback, if every read fails with permission denied after a correct code:** in the Rules Playground, try a read with a custom token payload containing `firebase.sign_in_second_factor`. If the RTDB rules engine doesn't expose it, replace that term with a custom claim `auth.token.mfa == true`, set at login by a Cloud Function `beforeSignIn` blocking function (needs Blaze, which you already have for Identity Platform).

## C. Accounts and roles (no hard-coded accounts)
- **Students** register in the app with **Sign up** (only `@ciit.edu.ph`), verify their email, then set up Google Authenticator.
- **Drivers** are created by an admin only:
  1. Authentication → Users → **Add user** (email + temporary password). Any email works for drivers.
  2. Open the verification link: sign in once in the app and tap "Resend email", or mark the user verified with the Admin SDK.
  3. `node admin.js set-driver driver@example.com` writes `users/{uid}/role = "driver"`. Without the script: Realtime Database → Data → add `users/<uid>/role` = `driver` (the UID is in Authentication → Users).
  4. The driver signs in and **must** set up Google Authenticator before reaching the driver panel.
- The app never writes roles, and the rules make `users/` read-only for clients.

## D. Data you'll want to adjust
1. **Tower coordinates**: `app/src/main/java/ph/edu/ciit/shuttletracker/domain/TowerGeo.kt`.
2. **Timetable**: edit `firebase/schedule.example.json`, then run `node admin.js upload-schedule ../firebase/schedule.example.json`. Phones update live and cache it offline. The bundled fallback lives in `domain/ScheduleEngine.kt` (`DEFAULT`).
3. **Real road path**: debug builds have a **Record route (debug)** item in the driver's profile menu.
   1. Start recording at one tower and drive to the other.
   2. Stop recording. Logcat tag `RouteRecord` prints a Kotlin list.
   3. Paste it into `RouteGeo.WAYPOINTS` (order: Interweave → Glitch).
4. **Advisor thresholds**: `domain/DispatchRules.kt`. **ETA constants**: `domain/EtaCalculator.kt`.

## E. Maps (optional)
- **Google Maps**:
  1. In console.cloud.google.com, enable the **Maps SDK for Android**.
  2. Create an API key restricted to Android apps, using the package name above and your SHA-1.
  3. Put `MAPS_API_KEY=...` in `local.properties`.
- Without a key the app uses **OpenStreetMap**. `MAP_PROVIDER=drawn` in `local.properties` selects the built-in drawn map.

## F. Notifications without the app open
- Spark-friendly default (what's implemented): a **foreground service**.
  - Students get a "Waiting for the shuttle" notification while they're in the queue or on board; it carries all alerts, even with the phone locked.
  - Drivers get "Sharing shuttle location" while online.
- **Optional upgrade: FCM push when the app is fully closed.**
  1. Write a Cloud Function on `shuttles/ST-01/events/{id}` (onCreate) that sends to FCM topic `tower_<target>` (or `all`).
  2. In the app, subscribe the waiting student to `tower_<pickup>`.

  The event documents already have `{type, text, target, ts}`, so no data change is needed. This needs Blaze, which you already have for Identity Platform.

## G. Build
- Android Studio (Ladybug or newer) with JDK 17 or 21. Run **Sync**, then **Run**.
- Command line:
  ```powershell
  ./gradlew assembleDebug
  ```
  ```powershell
  ./gradlew testDebugUnitTest
  ```
  ```powershell
  ./gradlew lintDebug
  ```
