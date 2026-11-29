# DECISIONS

Defaults I chose where the brief left room. Change them freely; the location of each one is given.

## Plan (Phase 1): milestones in dependency order
1. **Pure logic** (`domain/`): `Model.kt`, `TowerGeo.kt` + `RouteGeo`, `ScheduleEngine.kt`, `EtaCalculator.kt`, `DispatchRules.kt`, `QueueAggregator.kt`, `TripLog.kt`, `BoardingDetector.kt`, `LoginFlow.kt`, with unit tests in `app/src/test`.
2. **Backend**: `data/ShuttleRepository.kt`, `FirebaseShuttleRepository.kt`, `ServerClock`, `firebase/database.rules.json`. Delete `ShuttleSim` and `CloudSync`.
3. **Auth + TOTP**: `data/AuthRepository.kt`, `auth/AuthViewModel.kt`, `screens/login/*` (login, sign-up, verify, enroll, code, lost-authenticator, not-configured).
4. **Driver**: `driver/DriverSession.kt`, `DriverViewModel.kt`, the existing screens rewired, `TripsScreen.kt`, `service/DriverLocationService.kt`.
5. **Student**: `student/StudentSession.kt`, `StudentViewModel.kt`, the screens rewired, `service/StudentWaitService.kt`.
6. Notifications and permissions: `data/Notifier.kt`, the manifest.
7. UI polish: insets and scroll in `FigmaScreen`, the 12-unit minimum text size, offline banners.
8. Docs: README, SETUP, TESTING, a GPX file and `tools/`.

## Architecture
- **No DI framework.** `ShuttleApp` (the Application class) creates one `AppGraph`, which holds the repository, auth, prefs and the two sessions. It's a plain constructor-injected container, not mutable global state. ViewModels get it through `(application as ShuttleApp).graph`.
- **Sessions own the live logic.** `DriverSession` and `StudentSession` are plain Kotlin classes with no Compose. Both the foreground services and the ViewModels need them: the service keeps the process alive and feeds GPS, and the ViewModel maps session state to UI state. Each session is started on sign-in and cancelled on sign-out.
- **Orientation is locked to portrait** (allowed by the brief). Process death is handled by restoring from the database: the student's `queue/{uid}`, and the driver's `state` plus the in-progress trip.

## Data and rules
- **Roles.** A driver is a user with `users/{uid}/role == "driver"`, set by an admin only (console or `tools/set-role.js`). Every other verified `@ciit.edu.ph` user is a student, so no role node is written for students.
- **Second-factor claim.** The rules check `auth.token.firebase.sign_in_second_factor != null`. That claim is in the Firebase ID token (`GetTokenResult.getSignInSecondFactor()` on Android, and Firestore rules document it). I could not find official Realtime Database documentation listing this nested claim, so **scenario 12 in TESTING.md checks it**. If your project rejects every read after a correct TOTP login, see the "Fallback" note in `SETUP_FIREBASE_AND_MAPS.md`.
- **`REQUIRE_2FA_FOR_STUDENTS = true`** lives in `domain/LoginFlow.kt`. The rules require the factor for everyone. If you relax it for students, also change the `isStudent` helper in the rules; this is marked in a comment there.
- **Boarding has one mechanism: the driver's seat counter is the source of truth.** When a student taps "I'm boarding" (or is detected on board), the phone removes its queue entry and writes `boardings/{uid}`. The driver's app adds +1 seat once per uid per dwell, and the driver can still correct with −/+. The driver clears processed boardings at departure.
- **Arrival seats.** On arrival, seats reset to 0 ("everyone got off") and a 10-second **Undo** chip appears, so seats are never stale. This was the brief's default.
- **Trip counter.** A trip is one completed one-way run. The number is assigned at completion, inside the `counters/{date}` transaction, which also stores `counted/{tripId}`, so a repeated completion is a no-op (exactly once). The date key comes from server time in Asia/Manila.
  - *Concern:* students may expect a trip number while the shuttle is driving. The student line shows "Trip N today", where N = completed + 1 for the trip in progress or the next one. This is the brief's definition.
- **Events (announcements)** are push-id children of `events/`. Students listen with `orderByChild('ts').startAt(sessionStart)` and dedupe ids per device. The driver prunes events older than 2 h when going online.
- **Schedule** lives at `schedule/default/{INTERWEAVE|GLITCH}` with 24 h `"HH:mm"` strings, plus `peaks`, `serviceDays` and `holidays`. The bundled fallback is in `ScheduleEngine.DEFAULT`, and Firebase disk persistence plus `keepSynced` caches it offline. Service runs Monday to Saturday.
- **Queue staleness.** The student heartbeat runs every 60 s, and the driver ignores entries with `lastSeen` older than 180 s. Entries are also removed by `onDisconnect`.
- **Driver liveness.** Heartbeat every 10 s with `updatedAt = ServerValue.TIMESTAMP`; `onDisconnect` sets `connected=false` but keeps the status so the trip can resume. Students show "Driver offline" when `connected == false` or `updatedAt` is more than 45 s old.

## ETA / advisor
- The constants are at the top of `EtaCalculator.kt` (walk-down buffer 60 s, stale after 30 s, default dwell 120 s, minimum ride 45 s, 4 m/s fallback speed) and of `DispatchRules.kt` (per the brief).
- **"Nobody anywhere and already past the scheduled time"**: the advisor says "Leave when someone appears", with an idle limit of `IDLE_LIMIT_SEC = 600` after which it says leave on schedule.

## Notifications / services
- **Driver service type `location`.** This is the only type allowed for continuous GPS, and it has no time limit on Android 14 or 15. It's started from the UI when the driver goes online, which is a foreground start and so allowed.
- **Student service type `location`** when location permission is granted (on-device boarding detection while waiting), otherwise **`dataSync`**. `dataSync` has a 6 h daily limit on Android 15, which is fine for a waiting session. The service stops by itself when the student boards, arrives or cancels. `specialUse` was avoided because it needs a Play review justification.
- **FCM is not used** (it needs Blaze + Cloud Functions to send). The `events/` model is designed so a Function can later fan out to FCM topics `tower_INTERWEAVE` / `tower_GLITCH`; see the SETUP doc.

## UI
- **Canvas.** `FigmaScreen` pads for system bars and display cutout, always scrolls vertically when the canvas is taller than the screen, and caps the font scale at 1.15, because the free-positioned canvas can't reflow bigger text. A minimum of 12 design units is enforced inside `FigmaText`.
- **Live screens merged.** The six student live screens (waiting, notified, arriving, delay, van full) were really one layout with hard-coded texts. They're now a single `StudentLiveScreen` that picks its title, banner, chip and colours from real state, with the same visuals.
- **Inter font is not bundled.** It would mean downloading font files, which I didn't do without asking. The TODO in `Theme.kt` has the exact steps.
- **Driver's "resend in 60 s" lock removed.** It's replaced by a 3-second double-tap guard. There is no student cooldown anywhere.

## Smaller defaults
- **Peak windows** are 10:30–11:20, 12:30–13:20 and 15:00–15:50. The brief said 10:30–11:10 and so on, but the old Glitch column marked 11:20 / 13:20 / 15:50 as peak, so the windows were widened to include them. Edit `schedule/default/peaks`.
- **"I've arrived" button** on the driving screen: a manual fallback for when GPS can't confirm arrival (weak signal near buildings). It's never required while driving.
- **Boarding seats.** Each student "I'm boarding" signal adds one seat once per dwell. On arrival, seats reset to 0 with a 10 s Undo.
- **Driver auto-departure** is on by default and can be turned off in the profile menu.
- **Student alerts only pop for students who are waiting or on board.** Idle viewers see driver messages in the app but get no notification spam.
- **`app/google-services.json` is in `.gitignore`.** Remove that line if your repo is private and you want it committed.
- **`local.properties`** was created on this machine with only `sdk.dir`, because the build needs it. It's git-ignored.
- **Sheets opened over a screen** (settings, ETA info, help) close with their buttons. Tapping outside doesn't close them, because the scrollable canvas receives the tap.
- **"Last 7 days" trip summary** was not built (it was optional); the counters per date make it a small follow-up.
