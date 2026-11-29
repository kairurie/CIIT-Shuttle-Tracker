# CIIT Shuttle Tracker (Kotlin / Jetpack Compose)

Open this folder in Android Studio (Ladybug or newer) -> Sync -> Run.

Test accounts (hard-coded in data/AuthRepository.kt):
- student@ciit.edu.ph / stud3NT!  -> Student panel
- driver@ciit.edu.ph  / driv3R!   -> Driver panel

Flow: Loading (logo + travelling dot) -> Login (role detection) -> Student or Driver panel.

Every element is a free-positioned layer: FigmaBox/FigmaText/FigmaCircle(x, y, w, h) on a 390x844 canvas.
Change the numbers to move anything; nothing is nested or constrained.

Demo: the shuttle is simulated (data/ShuttleSim.kt, 60 s trip). Real GPS + Firebase + Google Maps come next.
Not yet done: Inter font (see ui/theme/Theme.kt), tower photos are placeholders in res/drawable-nodpi.
This code has NOT been compiled yet - expect a few small import/type fixes on first build.

## Live mode (Firebase + Google Maps)
See SETUP_FIREBASE_AND_MAPS.md. Without those files the app runs on the offline simulator.
