# AUDIT — CIIT Shuttle Tracker (Phase 0)

Audit of the code as received at commit `cc81d7f` ("Initial commit").
The baseline compiled (`./gradlew :app:compileDebugKotlin`, JDK 21, AGP 8.7.3). Every item below was checked against the source.
Paths are relative to `app/src/main/java/ph/edu/ciit/shuttletracker/` unless they say otherwise.

Severity: **Blocker** = the app can't do its real job · **High** = wrong data or a security hole · **Medium** = real users will hit it · **Low** = polish.

## A. Demo code and fake data

| ID | File:line | What's wrong | Why it matters | Sev | Planned fix |
|---|---|---|---|---|---|
| A1 | `data/ShuttleSim.kt` (whole) | A global simulator fakes 60-second trips, starts with `queued = 3` and `seatsTaken = 5`, and is also the state store used in live mode. | Every screen reads fake data, and live data is mixed into a simulator object. | Blocker | Delete it. Add a `ShuttleRepository` interface with one implementation, `FirebaseShuttleRepository`, plus `DriverSession` / `StudentSession` and ViewModels. |
| A2 | `data/AuthRepository.kt:22-25,40-45` | When Firebase is missing, login checks hard-coded passwords (`stud3NT!`, `driv3R!`). | Passwords sit in source, and the app runs on fake data without saying so. | Blocker | Remove the accounts. With no `google-services.json`, show an "App not configured" screen. |
| A3 | `data/AuthRepository.kt:53` | A failed sign-in silently creates the account with `createUserWithEmailAndPassword`. | Anyone who knows the seed passwords gets an account. | High | Remove. Add a real sign-up flow, limited to `@ciit.edu.ph`. |
| A4 | `student/WaitingScreen.kt:23-24` | Tapping the Live chip fakes a delay. Tapping "Seats left" fakes a full van. | Hidden hooks; the states aren't real. | High | Remove. Compute delay and van full from published state. |
| A5 | `student/NotRunningScreen.kt:38` | Tapping the "Next trip" card starts the demo shuttle. | Hidden hook. | High | Remove. The card shows the real next departure. |
| A6 | `student/StudentPanelScreen.kt:58,61` | Long-pressing the heading signs out; long-pressing the Glitch card forces "not running". | Hidden hooks, and there's no visible way to sign out. | High | Remove. Add a visible profile button leading to an Account screen. |
| A7 | `student/StudentRoot.kt:24-31` | A local countdown (`waitSec = 360`) runs when not in cloud mode. | Fake ETA. | Blocker | Replace with `EtaCalculator`. |
| A8 | `student/ShuttleArrivingScreen.kt:22`, `StudentRoot.kt:64` | "Get ready" calls `ShuttleSim.startTrip(INTERWEAVE)`. | A student button starts the shuttle. | Blocker | Remove. Boarding is detected, or the student taps "I'm boarding". |
| A9 | `driver/DriverCommon.kt:316` | The text "Sample data · counts only" is shown on the driver panel. | Demo leftover. | Low | Remove. |
| A10 | `driver/DriverCommon.kt:218-220` | "GPS strong" and "84%" are fixed strings. | The driver sees a fake GPS status. | Medium | Show real GPS accuracy and internet state. |

## B. Logic and product flaws

| ID | File:line | What's wrong | Why it matters | Sev | Planned fix |
|---|---|---|---|---|---|
| B1 | `StudentRoot.kt:58,70,72` | `studentNotifyDriver(Tower.INTERWEAVE)` is hard-coded. | Students at Glitch can't be picked up. | Blocker | Track a pickup tower everywhere, supporting both directions. |
| B2 | `StudentRoot.kt:50-55`, `AlreadyHereScreen.kt` | GPS never decides which tower the student is at. "Allow" always goes to the "already here (Interweave)" hint. | Wrong pickup tower. | Blocker | Detect the tower from GPS (within 90 m); otherwise ask "Where are you now?". |
| B3 | `WaitingScreen.kt:24`, `DriverNotifiedScreen.kt:54`, `DelayScreen.kt:25`, `VanFullScreen.kt:24`, `ShuttleArrivingScreen.kt:23` | `seatsLeft = 5` and `waiting = 10/11` are literals. | Fake numbers shown to students. | High | Feed from published `seatsTaken`/`capacity` and the queue count per tower. |
| B4 | `driver/DriverRoot.kt:76-77` | The other tower's count is `else 12`. | The driver sees a made-up queue. | Blocker | Count the queue per tower. |
| B5 | `DriverRoot.kt:39,55,114-115` | `boarded` is a local variable reset to 11 and never published. | Seats seen by students never change. | High | The driver's +/- writes `state/seatsTaken`. |
| B6 | `data/CloudSync.kt:94,151` | `snap.childrenCount` counts every child as one number. | The driver can't see who waits at which tower. | Blocker | Use `QueueAggregator`: waiting/coming per tower, oldest wait, ghost timeout. |
| B7 | `CloudSync.kt:100-104` | `queueRef.removeValue()` runs when a trip ends. | Wipes the other tower's students, who are exactly the people the driver needs to see. | Blocker | Remove. Entries are removed only per student (cancel, board, disconnect, 3-min heartbeat timeout). |
| B8 | `CloudSync.kt:161` | Queue entries have no `onDisconnect` and no heartbeat. | Ghost students after an app kill or loss of signal. | High | Add `onDisconnect().removeValue()`, a `lastSeen` heartbeat every 60 s, and a 180 s stale filter on read. |
| B9 | `DriverRoot.kt:101` | The power button calls `setActive(true)` then `startTrip(dir)` with a default of GLITCH. | No "online, boarding at tower X" state, which is the core state of the app. | Blocker | Use phases OFFLINE → AT_TOWER → EN_ROUTE → AT_TOWER, with the tower detected from GPS plus a manual override. |
| B10 | `StudentRoot.kt:35` | ETA is 360 when idle and `eta + 300` when the shuttle heads away. | Wrong ETA in most cases. | Blocker | `EtaCalculator` covers the five cases, with smoothing and confidence. |
| B11 | `data/TowerGeo.kt:24` | Progress uses a straight-line projection. | Wrong progress and ETA on a bent road. | Medium | Add a `RouteGeo` polyline with snapping (straight line as fallback) and a debug "Record route" button. |
| B12 | `OnBoardScreen.kt:17` | `etaSec * 9` "9-minute display" scaling. | Fake time. | High | Use the real ETA. |
| B13 | `StudentRoot.kt:66` | The arrived screen has fixed "Interweave / Glitch / 1 min". `ArrivedScreen.kt:45,48-49` hard-code "Glitch Tower". | Wrong for the reverse direction. | High | Use the real left tower, arrived tower and measured ride time. |
| B14 | `driver/NotifySheet.kt:47,54` | The selected `sel` message is never passed to `onSend`. | The driver's message never reaches students. | High | Send it as an event `{type, text, target}`. |
| B15 | `CloudSync.kt:166`, `ShuttleSim.kt:57` | `driverNotified` is a boolean, and the listener uses `distinctUntilChanged().drop(1)`. | Only the first notification ever fires. | High | Use events with unique push ids, deduplicated per device. |
| B16 | `data/Notifier.kt` | Notifications fire only from an in-app listener, with a single fixed id 1001. | Nothing arrives when the phone is locked, and each alert overwrites the last. | Blocker | Add a `StudentWaitService` foreground service, one channel per purpose and unique ids. |
| B17 | Manifest, `CloudSync.kt:65` | Driver GPS runs inside the UI process with no foreground service. | GPS stops when the screen is off. | Blocker | Add a `DriverLocationService` (type `location`) and the `FOREGROUND_SERVICE_LOCATION` permission. |
| B18 | `CloudSync.kt:127` | "Fresh" compares this phone's clock with another phone's `updatedAt`. | Clock skew makes a live driver look offline (or a dead one alive). | High | Use `ServerValue.TIMESTAMP` and `.info/serverTimeOffset` (`ServerClock`). |
| B19 | `CloudSync.kt:82` | State is written only when the StateFlow changes (`sample`). | A boarding driver looks offline after 90 s. | High | Add an explicit heartbeat every 10 s. |
| B20 | `CloudSync.kt:83` | `setValue(map)` overwrites the whole node every 1.5 s, including null lat/lng. | Wastes bandwidth and races. | Medium | Use `updateChildren` with only changed fields, throttled to at most every 3 s. |
| B21 | `ScheduleData.kt`, `ScheduleScreen.kt:18-22`, `DriverScheduleScreen.kt:17-27`, `EditDepartureSheet.kt:91`, `NotRunningScreen.kt:41`, `DriverReadyScreen.kt:40-44` | Three timetables plus four more fixed times, with `pastCount = 11` and `nowIndex = 10`. | Times are inconsistent and ignore the clock. | High | One `ScheduleEngine` with a bundled default, overridable from `schedule/` in the database, using Asia/Manila time. |
| B22 | `DriverActiveScreen.kt:52-57,65` | "Every 5 seconds" (the code uses 3), "4 min late", "11:45 · left 11:49", "ETA 11:54 AM". | Fake numbers on the driving screen. | High | Compute all of them from state. |
| B23 | `DriverRoot.kt:53-58` | The boarding timer is a fixed 300 s countdown. | Unrelated to anything real. | Medium | Show dwell time since arrival and the advisor's max-wait countdown. |
| B24 | `EditDepartureSheet.kt:104`, `DriverRoot.kt:137` | "Edit departure" only edits a label, and "Delete" just closes. | Students never see the change. | Medium | Publish `expectedDepartureMs`/`delayMin`. "Delete" clears the override or skips a trip, after confirmation. |
| B25 | `DriverRoot.kt:52` | `if (departureLabel == "10:00 AM") setDeparture("11:45 AM")`. | Magic strings. | Low | Removed along with A1. |
| B26 | `StudentRoot.kt:19`, `DriverRoot.kt:33-44`, `nav/AppNav.kt:24` | Flow state lives in `remember`, so rotation or process death resets it. | A waiting student loses the session. | High | Use ViewModels, lock portrait, and restore the session from `queue/{uid}`. |
| B27 | `CloudSync.kt:54` | `stop()` calls `ShuttleSim.reset()`; `start()` calls `stop()` first. | Navigating between panels wipes state. | Medium | Sessions are scoped to the signed-in role. |
| B28 | `CloudSync.kt:174` | The student's "arrived" check needs `st.tripRunning`, which is already false when the driver finishes. | Arrival can be missed. | Medium | The student session detects arrival from shuttle state and their own GPS. |
| B29 | `StudentRoot.kt:43` | `startWaiting()` jumps to NOT_RUNNING when the driver is offline, so a student can't register for the next trip. | Students can't signal demand before the driver comes online. | Medium | Allow "I'm waiting" at any time; the driver sees the queue as soon as they go online. |
| B30 | No counter at all | No trip counter and no daily stats. | Requested feature (D8). | High | `TripLog` (pure) plus transactional `counters/{date}`. |

## C. Security and auth

| ID | File:line | What's wrong | Why it matters | Sev | Planned fix |
|---|---|---|---|---|---|
| C1 | `firebase/database.rules.json:6-9` | Any signed-in user can write their own `role` once, including `driver`. | Anyone can become a driver. | Blocker | Make roles admin-only (console or a `tools/` script). A student is a verified `@ciit.edu.ph` user. |
| C2 | `AuthRepository.kt:62` | The client writes its own role on first login. | Same hole as C1. | Blocker | Remove. |
| C3 | rules | No shape validation on `queue` or `state`. | Junk data, oversized writes, spoofed fields. | High | Add `.validate` for each field (enums, number ranges, `now`-bounded timestamps, `$other: false`). |
| C4 | rules | No second factor, no email verification, no domain restriction. | A password-only session can read and write everything. | Blocker | Require `auth.token.firebase.sign_in_second_factor`, `email_verified` and the `@ciit.edu.ph` domain (drivers exempt from the domain). |
| C5 | rules `queue/.read` | Any signed-in user reads all queue uids. | Low risk, since entries hold no personal data; keep it that way. | Low | Entries hold only tower, status and timestamps. Students can read the queue (needed for "N waiting") but uids aren't shown. |
| C6 | `AuthRepository.kt:68` | Raw exception messages are shown to users. | Confusing, and may leak internals. | Low | Map errors to friendly messages (`AuthErrors`). |
| C7 | `README.md` | Test passwords are published. | Credential leak. | High | Remove from the docs. |
| C8 | Manifest `allowBackup="true"` | The Firebase auth session can be restored onto another device through backup. | Session portability. | Medium | Set `allowBackup="false"`. |
| C9 | No FLAG_SECURE | Not applicable yet. | Needed for the TOTP secret screen. | — | Add `FLAG_SECURE` on enroll and code screens. |

## D. Lifecycle, threading, crashes

| ID | File:line | What's wrong | Why it matters | Sev | Planned fix |
|---|---|---|---|---|---|
| D1 | `CloudSync.kt:95,144,152` | Every `onCancelled {}` is empty. | Permission-denied errors are silent, and the app shows stale data forever. | High | Close the `callbackFlow` with the error; the UI shows "Can't reach server". |
| D2 | `CloudSync.kt:23-32`, `ShuttleSim.kt:46` | Global singletons with `Dispatchers.Main` scopes that are never cancelled (ShuttleSim). | Leaks and cross-session bleed. | Medium | Sessions own their scope and are cancelled on sign-out. |
| D3 | `nav/AppNav.kt:26-33` | The permission result only calls `restartLocation`; denied and permanently-denied are not handled. | The student is stuck. | High | Track permission state (not asked, denied, permanently denied → open settings, location services off → resolution prompt). |
| D4 | `LocationProvider.kt:27` | Students run HIGH_ACCURACY GPS every 3 s. | Battery drain. | Medium | Students use BALANCED at 10 s, upgraded only near the shuttle or on board. |
| D5 | `LocationProvider.kt:32` | `requestLocationUpdates` can throw SecurityException if permission is revoked mid-flow. | Crash. | Medium | Wrap in try and close the flow. |
| D6 | `OsmCampusMap.kt:98-103` | `MyLocationNewOverlay` is enabled but never disabled. | GPS keeps running after the screen leaves. | Medium | Disable in `onDispose`. |
| D7 | `GoogleCampusMap.kt:66,68` | `rememberMarkerState` is called inside the GoogleMap content lambda. | OK, but each tower marker re-creates state when the map recomposes. | Low | Hoist the marker states. |
| D8 | `LoginScreen.kt:45-53` | Login runs in `LaunchedEffect(busy)` with a fake 700 ms delay. | Rotation restarts the login. | Low | Move login into `AuthViewModel`. |
| D9 | `EndTripDialog.kt:59-61` | `onConfirm` runs inside a coroutine launched from a pointer-input scope. | OK. | — | Keep. |
| D10 | `ShuttleSim.kt:59-60` | `queued + 1` on notify, `- 1` on cancel. | Double counts and negative drift. | High | Key the entry by uid so writes are idempotent. Counts are derived, never incremented. |

## E. UI / UX

| ID | File:line | What's wrong | Why it matters | Sev | Planned fix |
|---|---|---|---|---|---|
| E1 | many (e.g. `DriverCommon.kt:245,250`, `EditDepartureSheet.kt:78,84`, `StudentCommon.kt:282,363`) | Text at 8 to 10 design units. | Unreadable, especially for the driver. | Medium | Enforce a 12-unit minimum in `FigmaText`; driver-critical text at 16 or more. |
| E2 | `ui/figma/FigmaLayout.kt:53-71` | The canvas is scaled by width only and doesn't scroll (except login). With edge-to-edge, the status bar overlaps the top bar. | Controls get cut off on 360x640; the back button sits under the status bar. | High | Pad `FigmaScreen` by system bars and cutout, always allow scrolling, and cap font scale at 1.15. |
| E3 | `DriverCommon.kt:213,357`, many | Touch targets of 24 to 32 units (profile 32, links 24). | Below the 48 dp minimum. | Medium | Use at least 44 to 48-unit hit areas. |
| E4 | `FigmaIcon`, many | `contentDescription = null` on meaningful icons and on clickable boxes with no semantics. | Screen readers can't use the app. | Medium | Add semantics to buttons and an `onClickLabel`. |
| E5 | `LocationSkippedScreen.kt` | Only a banner; "Pickup: Interweave" is hard-coded. | No real manual pickup choice. | High | "Where are you now?" chooser for both towers. |
| E6 | No offline / GPS-off / permission states | — | Users don't know why nothing updates. | High | Add banners: Offline, Location off, GPS weak, Can't reach server. |
| E7 | `Theme.kt:43` | Inter isn't bundled. | Typography differs from Figma. | Low | Keep the TODO (font files need a manual download; see DECISIONS). |
| E8 | `DriverMapOverlay.kt:28`, `StudentCommon.kt:237` | The "Locate" / recenter buttons do nothing. | Dead controls. | Low | Hide them on the drawn map; on Google/OSM, recentre the camera (Google only) or hide. |
| E9 | `DriverControls` | "Notify Students" sits on the READY (offline) screen too. | Notifying while offline is confusing. | Low | Allowed (for example "Delayed"), but labelled clearly. |

## F. Build and config

| ID | File | What's wrong | Sev | Planned fix |
|---|---|---|---|---|
| F1 | `app/build.gradle.kts` | No test dependencies and no `src/test`. | Medium | Add JUnit 4 and kotlinx-coroutines-test. |
| F2 | Manifest | Missing `FOREGROUND_SERVICE*` permissions, `<service>` entries and an Application class. | Blocker (for B16/B17) | Add them. |
| F3 | `README.md` | Says "This code has NOT been compiled yet". | Low | Update. |
| F4 | `firebase/database.rules.json` | Root is `shuttle/`, not `shuttles/ST-01`. | Medium | Use the new model. |

## Top 10 (most serious)

1. **C1/C2**: any user can make themselves a driver (client-writable role).
2. **C4**: no second factor, verification or domain check; a password-only session controls the shuttle.
3. **A1/A2/A7/A8**: the app is driven by a simulator, with hard-coded accounts and an offline fake fallback.
4. **B6/B4**: the queue is not per tower, and the driver sees a fake "12" for the other tower.
5. **B7**: ending a trip wipes the whole queue, deleting the stranded students at the other tower.
6. **B17**: driver GPS dies with the screen off (no foreground service).
7. **B16/B15**: notifications only fire in the foreground, and only the first one ever.
8. **B1/B2**: only the Interweave → Glitch direction works, and the tower is never detected.
9. **B10/B18/B19**: the ETA is a hack, "online" depends on phone clocks, and there's no heartbeat.
10. **B9**: going online starts a trip immediately; the dwell/boarding state doesn't exist.
