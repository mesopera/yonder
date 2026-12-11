# Yonder build report (2026-12-11)

Milestones M0–M8 from `PLAN.md` are implemented, following `design/DESIGN.md`.

## Status

- 88 unit tests pass in 17 test classes.
- 11 screen goldens verify:
  - 8 design screens
  - the launcher icon, themed icon and splash
  - 2 smoke tests that launch the real `MainActivity`, one at start-up and one handling a shared Google Maps link
- The release APK is **2.9 MB**, shrunk with R8 (the target was under 6 MB). The debug APK is 39 MB because it isn't shrunk.
- Not verified, because there's no phone here: real sensors and GPS, haptics, and live calls to Overpass and Photon. All of these are covered by unit tests against fakes and a mock server.

## Where the APKs are

- Locally, after `./gradlew :app:assembleDebug :app:assembleRelease`:
  - `app/build/outputs/apk/debug/app-debug.apk`
  - `app/build/outputs/apk/release/app-release.apk`
- From CI, after a push to `main`: open the repo's Actions tab, pick the latest "Android" run, and download the `yonder-apks` artifact.

## What's built

- **Compass screen:** the dial and glass arrow are ported 1:1 from the prototype and match the design screenshots.
- **Target sheet:** opens as a transform from the chevron, and predictive back scrubs it closed.
- **States:** aligned, searching, arrived, calibrating, magnetic-north fallback, and a 4-second message on failure.
  - Arrival turns on at 20 m and off again at 35 m.
  - Calibration turns on when heading accuracy is worse than 30°, and off again below 25°.
- **Heading:** comes from the rotation-vector sensor and is corrected by the local magnetic declination. It's smoothed with the One Euro filter and animated with springs, without recomposing on every frame.
- **Nearest place:** uses OpenStreetMap through Overpass.
  - About 35 categories, each searched at 2, 5, then 15 km.
  - Brands and names are searched out to 30 km, then fall back to Photon.
  - Requests are limited to one per second, cached, and time out after 10 s.
- **Share from Google Maps:** coordinates are read from the link. Short links are followed by hand for up to 5 redirects, consent pages are unwrapped, and the place is looked up by name if nothing else works.
- **Storage:** DataStore keeps the current target and up to 3 recent searches. Presets aren't added to recents.
- **Icon and splash:** generated from the real arrow outline by `tools/make_icons.py`.
- **CI and Codespace:**
  - `.github/workflows/android.yml` runs the tests and builds both APKs.
  - `.devcontainer/` sets up JDK 21 and the Android SDK.

## Open items before publishing

1. Release builds are signed with the debug key. Create a real release key.
2. Confirm the licence for the Heming font.
3. The User-Agent is `Yonder/<version> (Android)` and has no contact URL. Add one if you want it.
4. Text in the sheet's chips and footer renders slightly wider than in the design. This is a minor polish item.
5. On a 2-core Codespace, R8 can run out of memory. If it does, retry, or let CI build the release APK.
