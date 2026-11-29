# Turning on Firebase + Google Maps

The app runs WITHOUT any of this (offline simulator + drawn map). Each part switches on by itself:
- `app/google-services.json` present  -> Firebase login + live shuttle sync
- `MAPS_API_KEY` in local.properties   -> real Google Map

## A. Firebase (about 10 min)
1. console.firebase.google.com -> Add project -> name it "CIIT Shuttle Tracker" (Analytics: off is fine).
2. Project overview -> Add app -> Android. Package name: `ph.edu.ciit.shuttletracker`. Register.
3. Download `google-services.json` and put it in the `app/` folder (next to `app/build.gradle.kts`).
4. Build -> Authentication -> Get started -> Sign-in method -> enable **Email/Password**.
5. Build -> Realtime Database -> Create database (pick Singapore, start in locked mode).
   Then open the **Rules** tab, paste the contents of `firebase/database.rules.json`, press Publish.
6. Sync Gradle and run. The first login of student@ciit.edu.ph / stud3NT! and driver@ciit.edu.ph / driv3R!
   creates those two accounts in Firebase and saves their role. After that you can also add more users
   in Authentication -> Users (new users default to "student").

## B. Google Maps (about 10 min)
1. console.cloud.google.com -> create/select a project (can be the same Firebase project).
2. Billing -> link a billing account (required by Google; the free monthly usage covers a pilot).
3. APIs & Services -> Library -> enable **Maps SDK for Android**.
4. Credentials -> Create credentials -> API key. Then restrict it: Application restrictions = Android apps,
   add package `ph.edu.ciit.shuttletracker` + your debug SHA-1 (Android Studio: Gradle panel ->
   app -> Tasks -> android -> signingReport).
5. Add `MAPS_API_KEY=your_key` to `local.properties` (see local.properties.example). Sync + run.

## C. Set the real tower positions
Open `data/TowerGeo.kt` and replace the two placeholder coordinates with the exact ones
(Google Maps -> right-click the building -> click the numbers to copy).

## D. Test live mode
- Phone 1 logs in as the driver and allows location -> Go active -> Start trip (walk/ride toward the other tower).
- Phone 2 logs in as the student -> pick the tower -> sees the real ETA, can Notify driver, gets the alert,
  and "You have arrived" appears when the phone gets within 70 m of the destination tower.
- Indoors / no GPS: the trip will not advance. Remove google-services.json to use the offline simulator.

## Security notes (pilot)
- Role is saved by the app on first login. Fine for a pilot; before a real launch, set roles with Firebase
  custom claims from a trusted place (Cloud Function / admin) and tighten the rules.
- Never commit local.properties or the Maps key to a public repo.

## Free map option (no Google billing): OpenStreetMap
Leave MAPS_API_KEY out of local.properties and the app automatically shows OpenStreetMap.
Optional line in local.properties:  MAP_PROVIDER=osm   (or google, or drawn for the built-in drawn map)
OpenStreetMap's public tile server is fine for a pilot; for a big launch use a paid tile provider or Google.
