# TESTING

There's no demo mode or simulator. You test with real phones (or emulators), a real Firebase project, and GPS that is either real or mocked.

## 0. Automated checks
```powershell
./gradlew testDebugUnitTest
```
These are pure-logic JUnit tests in `app/src/test`: ETA model, verdict, class planner, smoothing, dispatch rules, route snapping and progress, arrival/departure/boarding detectors, queue aggregation (no duplicates, no cooldown, stale timeout), schedule engine (Asia/Manila, midnight, Sunday, holidays), trip counter (exactly once, incomplete, resume, daily totals), and the login state machine and code input.
```powershell
./gradlew assembleDebug lintDebug
```

## 1. Test without walking between buildings

**Emulator**
1. Extended controls (⋯) → **Location** → **Routes / Load GPX/KML** → `testing/shuttle_round_trip.gpx`.
2. Press **Play** on the *driver* emulator. The route is 60 s at Interweave, then about 70 s driving at roughly 4 m/s to Glitch, 2 min at Glitch, then the drive back.
3. Use playback speed 1x so the arrival detector sees real speeds.
4. Student emulator: Location → **Single points**. Paste a tower coordinate (`domain/TowerGeo.kt`) so the student is "at" that tower.

**Real phone**
1. Developer options → **Select mock location app**.
2. Use any GPS mock / joystick app, for example one that replays the same GPX.

> Mock fixes report `hasSpeed()` on most apps. Auto-departure needs a speed above 2 m/s; tap "Start trip" if your mock app reports no speed.

## 2. Accounts to prepare
- 1 driver account (role set by `tools/admin.js set-driver`). See SETUP C.
- 2 student accounts, registered in the app with `@ciit.edu.ph` emails you can open.
- Every account sets up Google Authenticator on first login.

## 3. Scenarios (two or three phones)

| # | Steps | Expected |
|---|---|---|
| 1 | Driver at Interweave (GPS or "GO ONLINE AT Interweave") → power. Student at Glitch → app detects Glitch → "Notify Driver: I'm waiting". | Driver: within about 3 s the Glitch tile turns yellow and pulses with 1. Banner "1 student waiting at Glitch Tower", plus vibration and sound. Advisor: **Leave now · 1 student waiting at Glitch Tower, none here**. |
| 2 | Driver taps "Start trip to Glitch Tower" (or drives away: auto-departure). Student locks the phone. | Student gets "Shuttle is on the way · Shuttle left Interweave, ETA N min". The verdict changes from "Stay inside" to **"Head down now"** with a notification while the screen is locked (walk-down 3 min + 1 min buffer). At about 60 s out: "Shuttle arriving in 1 min". On arrival: "Shuttle is here". |
| 3 | Student: notify → cancel → notify → cancel quickly, 5 times. | Works every time; nothing is locked. The driver's count goes 1/0/1/0 and never shows 2. |
| 4 | Driver kills the app mid-trip (swipe away + force stop). | Within 45 s (heartbeat 10 s + onDisconnect) students see "No shuttle running / Last seen N min ago". The queue is intact. The driver reopens within 20 min: the trip resumes (EN_ROUTE, "Trip to … resumed"). After 20 min it's closed as incomplete. |
| 5 | Student kills the app while waiting. | onDisconnect removes the entry at once. If the phone just loses signal, the entry ages out after 3 min (stale `lastSeen`). |
| 6 | Student A at Interweave (to Glitch) and student B at Glitch (to Interweave). | Same screens, mirrored: "Interweave → Glitch Tower" vs "Glitch Tower → Interweave", with the correct ETAs (heading to me vs heading to the other tower first). |
| 7 | Driver taps + until 16/16. | Students: "This shuttle is full", Van full chip, seats 0. Driver advisor: **Leave now, van full**. |
| 8 | Set student phone B's clock 5 min fast (turn automatic time off). | Both phones still agree the driver is online, because freshness uses server time (`.info/serverTimeOffset`). |
| 9 | While waiting: rotate (portrait is locked), background for 5 min, and kill the process ("Don't keep activities" or `adb shell am kill`). | Reopening shows the same pickup and waiting status, restored from `queue/{uid}`. The "Waiting for the shuttle" notification comes back. |
| 10 | Airplane mode on both phones for 1 min, then off. | Banners: student "You're offline · showing the last known data"; driver header "Offline", red chip. Everything recovers without a restart, and buffered driver writes are sent. |
| 11 | Test on 360x640, 393x852 and 412x915 with font scale 1.3 (Settings → Display → Font size). | Nothing is cut off. Screens scroll when the phone is short, and the font scale is capped at 1.15 inside the fixed canvas. Check the student live sheet bottom ("How is this ETA calculated?") and the driver "Today's schedule" link. |
| 12 | New student: sign up → verify → setup screen (QR + key) → confirm code → asked for the code again → in. Log out and in: password then code. Enter a wrong code. | Wrong code shows "That code is not right…". After 2 failures: the clock hint. **Rules check:** in Realtime Database → Rules Playground, simulate a read of `/shuttles/ST-01/state` as an authenticated user **without** `firebase.sign_in_second_factor`: **denied**. With `{"firebase": {"sign_in_second_factor": "totp"}, "email_verified": true, "email": "x@ciit.edu.ph"}`: **allowed**. |
| 13 | Driver completes 3 trips (I→G, G→I, I→G). | "Trips today" shows 3; Today's trips has 3 rows with directions, times, passengers and on-time chip. The next trip shows "Trip 4 today" for students. A 4th trip ended with Go offline mid-way is "Incomplete" and the count stays 3. Killing and reopening mid-trip doesn't change the count. On the next Manila day the count is 0. |
| 14 | Build without `app/google-services.json`. | The "App not configured" screen lists what's missing, with no fake data. |

## 4. Things to watch
- **Driver phone battery settings.** Some brands (Xiaomi, Oppo, Vivo) kill foreground services. Use profile menu → "Battery & background" → set to Unrestricted.
- **GPS indoors / under roofs.** If arrival isn't detected, the driver taps "I've arrived". Record the real route (debug menu) to improve progress.
- **TOTP codes failing.** The phone's clock must be automatic. The server accepts ±5 intervals (about ±2.5 min).
