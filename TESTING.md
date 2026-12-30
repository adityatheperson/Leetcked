# Verification guide

From the project root, use JDK 17 and Android SDK 36.

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
adb devices
ANDROID_SERIAL=DEVICE_SERIAL ./gradlew connectedDebugAndroidTest
```

Use a dedicated test emulator with no personal accounts. Instrumentation can reset application data. Look under app/build/reports for JUnit, lint and connected reports. HTTP fixtures exercise the client without relying on a LeetCode account.

## Acceptance procedure

The following is a checklist, not a record of passing tests.

- [ ] Install fresh. Navigate onboarding, try invalid input, retry, confirm profile details. Deny accessibility and confirm the dashboard explains that enforcement is inactive.
- [ ] Select Instagram and YouTube, relaunch and check both selections. Check Settings, launcher, dialer, keyboard, permission controller and Leetcked remain excluded. Change default roles and check again.
- [ ] Grant the service via Android Settings. Enable restrictions. Launch each target from launcher, recents and a notification. Open an unselected app. Switch directly between targets. Confirm a single blocker and functional Back, Home and Return Home.
- [ ] While blocked rotate, lock, wake, unlock, pull down notifications, disable and reconnect the service. Check for stuck windows, flashes and duplicate overlays. Try split screen and picture-in-picture separately.
- [ ] With authorized access, solve on a second computer. Tap Verify on the phone. Check both targets, title, time and one streak increment. Repeat verification. Disable networking, reopen both targets, restart Leetcked and reboot with networking off. Check both targets again.
- [ ] Keep a target open at local midnight. Confirm blocking resumes, yesterday fails and today's new submission succeeds. Repeat after sleep and timezone changes. Restore automatic date/time after testing.
- [ ] Change username during verification. Confirm no old result grants access. Clear local data and confirm history and selection disappear.
- [ ] On a locked day cancel emergency confirmation, reopen, wait five seconds and confirm. Check both apps, restart during the five minutes, then leave a target foreground until expiry. Confirm blocking resumes, a second use is refused and the streak is unchanged. Repeat on another day and verify a solve during bypass.
- [ ] Exercise each debug scenario. Install a separately signed release and check for absent controls and no shared progress.
- [ ] Repeat on Android 9 and a current Pixel and Samsung phone. Test large fonts, landscape, gesture navigation, three-button navigation and vendor battery restrictions.

## Observed device results

On a disposable Pixel 8 Pro Android 16 (API 36) emulator, the connected suite passed three Compose tests. These cover username validation and Activity recreation through permission setup, picker search and selection, and dashboard offline and success states.

A separate manual run installed the debug APK, chose the demo username, selected Clock and YouTube, enabled the service through Android Settings and enabled restrictions. Both targets displayed their own blocker. Return Home left YouTube. The five-second emergency confirmation opened Clock and the dashboard showed a decreasing five-minute timer with zero streak credit. After an explicit force-stop the remaining timer survived and Android had disabled service access. Re-enabling the service restored the test setup.

Clock remained open until the five-minute interval elapsed. The blocker returned automatically and Settings showed that emergency access had been used for the day. Selecting a simulated Medium result and verifying from the Clock blocker removed the overlay. With Wi-Fi and mobile data disabled, YouTube opened and Home showed two unlocked apps, one verified day and a labeled simulated submission. After installing the updated APK over the original and rebooting the emulator, the service remained enabled, Clock opened and Home still showed the saved unlock offline.

Advancing the debug clock to the next day restored blocking. Verifying a simulated yesterday submission returned “No accepted solutions found for today.” The blocker remained usable in landscape, Back returned to the launcher, and the overlay returned after opening the target from Recents and after screen sleep and wake.

## Build results

- assembleDebug and assembleRelease passed. The debug signature verified using apksigner. The release build is unsigned.
- testDebugUnitTest passed 66 tests covering 21 HTTP/client cases, 18 verification cases, 12 restriction cases, 8 streak cases, 6 verification controller cases and one calendar sweep.
- lintDebug passed with 0 errors and 43 warnings. 39 concern dependency versions and four concern UI style or Kotlin extensions. No lint baseline was added.

## Still unverified

No physical phone, Instagram, live LeetCode profile or real cross-device solve was tested. Clock replaced Instagram for the two-app demonstration. Real wall-clock midnight with a foreground target, notification launches, direct restricted-to-restricted switches, OEM process management, Android 9, split-screen, picture-in-picture and release installation still need device checks. The simulated date jump and the foreground emergency timeout exercise different parts of midnight enforcement.

## Keyboard and Recents regression check

The Android 16 emulator showed a full-height search field and the matching Clock result after typing “clo” with the software keyboard open. Four swipe-up-and-hold gestures moved focus to the launcher and tapping Clock in Recents restored blocker focus on all four returns. The baseline also blocked on this emulator, so the original Pixel failure still needs a physical retest. The updated debug and release builds, lint, unit suite and three connected tests passed.

## YouTube blocking

On the API 36 emulator, a locked YouTube launcher start returned to Home with the Leetcked panel visible. Some launches used the ordinary overlay instead. The settings shortcut opened the Android YouTube picture-in-picture detail page. A temporary build pointed the guard at a local test activity that entered real Android PiP. The cover aligned with the player and dragging the player down dismissed both. The fixture is absent from the delivered APK. Retest on a physical device with live YouTube playback, audio, player resizing, emergency access and expiry.

## Daily allowance

On the Android 16 test emulator, set a one-minute limit for Clock. After ten seconds in Clock, Home displayed 50 seconds. It remained at 50 seconds while Leetcked stayed open. After resuming Clock, it was still visible 47 seconds later and Leetcked had blocked it by 52 seconds. AllowanceTest covers cumulative usage, exact expiry, changing the limit, next-day reset and zero or disabled limits.

### Per-app limits

Check Cancel, immediate blocking, both sliders, one-minute adjustments and the 23h 59m maximum. Test switching between two timed apps, editing after partial usage, reopening after midnight, and migrating a shared limit. Verify that bulk selection preserves existing limits. The earlier Clock result covers the shared timer only.

Android 16 disposable emulator, per-app build — all three connected tests passed. A focused rerun checked Cancel, disabled Save at 24 hours and 60 minutes, and saving 23h 59m as 1,439 minutes. JVM tests covered independent usage and legacy carryover. Physical device enforcement remains untested for this build.

Slider build — all three Android 16 emulator tests passed, including Cancel, zero default, a one-minute increase and saving the maximum via slider accessibility actions. Physical drag feel remains untested.

## Native UI refresh

The Compose redesign passed 71 JVM tests, Android lint, debug and unsigned release assembly, and all three connected UI tests on a disposable Android 16 Pixel 8 Pro emulator. Reviewed onboarding, Home, Apps, Activity, Settings and the allowance dialog with the simulated profile. Checked the final slider at zero and 29 minutes. No physical-device, live-provider or enforcement retest for this visual change.
