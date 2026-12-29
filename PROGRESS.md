# Leetcked build log

## 1 · Foundation

Started from an empty Git worktree. Found Apple Silicon, Homebrew JDK 17, Android SDK 35/36, Gradle 8.11.1 and existing virtual devices. The default Java 27 installation is unnecessary. Created an ignored local SDK path and booted a disposable read-only Pixel 8 Pro API 36 instance for tests, leaving the existing emulator alone.

## 2 · Integration feasibility

Reviewed [LeetCode's terms](https://leetcode.com/terms/) under Use of Services. Anonymous automated access is unsupported for this integration. No direct LeetCode API test was performed. Use a local HTTP fixture for transport tests and an isolated debug simulation for device testing.

## 3 · Calendar rules and storage

Added domain contracts under app/src/main/java/com/leetcked/app/domain and Room, DataStore and GraphQL implementations under data. Both debug compile and runtime dependency graphs resolved. An independent JDK 17 run of the engine checked the first and last seconds of each 2026 day, adjacent out-of-range seconds and expiry in all 604 available zones. All 220,460 dates passed, including 407 days of nonstandard length. CalendarSweepTest preserves this check.

## 4 · Android restrictions

Added platform/InstalledApps.kt, service/LeetckedAccessibilityService.kt, service/BlockingOverlayManager.kt, AndroidManifest.xml and res/xml. The first compile surfaced an unavailable package-manager API. Replaced it with public intent resolution and fallback exclusions. Review led to a cold-start guard for unresolved packages, cancellation of stale overlay success animations and explicit DataStore backup exclusions.

## 5 · Interface

Added MainActivity, ui screens and ViewModel, source-set-specific development UI and adaptive icon resources. Corrected Compose imports during compilation. Three connected Compose tests passed on the API 36 Pixel 8 Pro emulator. The debug APK installed and launched. Manual tests used the Android accessibility disclosure and a simulated public profile.

## 6 · Validation

Both assembleDebug and assembleRelease produced APKs. The release artifact is unsigned. Inspected DEX entries for the simulation implementation and the Easy/expiry controls. All three markers were present in debug and absent in release. See TESTING.md for detailed device coverage.

Final QA corrected a mock DNS test implementation and guarded an API 29 dialer lookup for Android 9. The final build passed both variants, 66 JVM tests and lint with no errors. Emulator testing demonstrated a full five-minute emergency interval, a simulated unlock, persistence through reboot, next-day relocking and rejection of yesterday's submission. No physical phone or live service was used.
