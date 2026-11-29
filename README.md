# CIIT Shuttle Tracker (Kotlin / Jetpack Compose)

Live shuttle tracking between **Interweave Tower** and **Glitch Tower** (ST-01, 16 seats).
- **Students** see a real ETA to their tower and a "Stay inside / Head down now" verdict, can tell the driver "I'm waiting" from either tower, and get alerts with the phone locked.
- **The driver** sees how many students wait at each tower, gets "Leave now / Wait" advice, and has a trip counter.

There's no demo mode. The app needs a configured Firebase project (see **SETUP_FIREBASE_AND_MAPS.md**). Without one it shows "App not configured".

## Run
1. Follow `SETUP_FIREBASE_AND_MAPS.md`: Firebase, Identity Platform and TOTP, database rules, driver role.
2. Put `google-services.json` in `app/`, open the project in Android Studio, then Sync and Run.
3. Test with `TESTING.md`. It includes an emulator GPX route, so nobody has to walk between buildings.

## Code map
| Package | What's there |
|---|---|
| `domain/` | Pure Kotlin, unit-tested: `Model`, `TowerGeo` + `RouteGeo` (polyline snapping), `ScheduleEngine` (Asia/Manila), `EtaCalculator` (ETA, verdict, class planner, smoothing), `DispatchRules` (driver advisor; tune here), `QueueAggregator`, `TripLog` (trip counter, arrival/departure detectors), `BoardingDetector`, `LoginFlow` (2FA state machine). |
| `data/` | `ShuttleRepository` interface + `FirebaseShuttleRepository` (server time, `updateChildren`, transactions, onDisconnect), `AuthRepository` (email/password + TOTP MFA), `LocationProvider`, `Notifier`, `Prefs`. |
| `driver/` | `DriverSession` (phases, GPS, heartbeat, auto messages, seats, trips), `DriverViewModel`, screens (ready / driving / dwell + advisor), sheets (notify, edit departure), schedule, today's trips. |
| `student/` | `StudentSession` (pickup, queue entry, boarding/arrival detection, alerts), `StudentViewModel`, screens (where are you, live ETA, on board, arrived, not running, schedule, settings). |
| `service/` | Foreground services: `DriverLocationService` (type location) and `StudentWaitService` (location or dataSync). |
| `auth/`, `screens/login`, `screens/account` | Login, sign-up, verify email, Google Authenticator setup (QR), code entry, account. |
| `ui/figma` | The free-positioned 390x844 canvas system (`FigmaScreen`, `FigmaBox`, `FigmaText`, …), now inset-aware and scrollable. |
| `tools/admin.js` | Admin script: enable TOTP, set driver role, reset a lost authenticator, upload the schedule. |

Every element is still a free-positioned layer: `FigmaBox/FigmaText/FigmaCircle(x, y, w, h)` on a 390-wide canvas.

Docs: `AUDIT.md` (flaws found), `DECISIONS.md` (defaults chosen), `TESTING.md`, `SETUP_FIREBASE_AND_MAPS.md`.
Not bundled: the Inter font (see the TODO in `ui/theme/Theme.kt`). Tower photos are placeholders in `res/drawable-nodpi`.
