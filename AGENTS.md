# Working on Leetcked

Leetcked is a personal Android app. Keep it usable offline after verification. The phone owns the data and the user controls enforcement.

## Find the right code

Start in `app/src/main/java/com/leetcked/app`.

| Change | Start here |
| --- | --- |
| Calendar rules, streaks and time allowance | `domain/DailyVerificationEngine.kt`, `domain/Models.kt`, `domain/RestrictionManager.kt` |
| Request lifecycle and account changes | `domain/VerificationController.kt` |
| GraphQL, Room and DataStore | `data/` |
| Wiring and platform updates | `di/AppContainer.kt`, `platform/InstalledApps.kt` |
| Enforcement, overlays and floating video | `service/` and `app/src/main/res/xml/accessibility_service.xml` |
| Compose screens and navigation | `ui/LeetckedApp.kt` and `ui/LeetckedViewModel.kt` |

Use the Gradle version catalog. Keep variant-specific implementations in the matching debug and release source sets. Commit exported Room schemas with migrations when changing persistent tables.

## Preserve these behaviors

- Compute local midnight with java.time and the injected clock. Test DST, timezone changes, future timestamps and expired credit. Never count an emergency bypass as a solve.
- Keep account revision checks when committing network results. Preserve valid credit on failures. Use mock HTTP responses for automated tests. Never collect login credentials, cookies or session tokens.
- Prompt for a separate daily allowance of 0–1439 minutes per new app. Preserve legacy shared timers until edited. Zero means immediate blocking. Pause metering during screen-off, bypass and verified access. Changing the limit preserves elapsed use.
- Keep Settings, Home, dialers, input methods and Leetcked accessible. Fail open on uncertain package identity. Check focus before global navigation actions. Do not inspect accessibility node trees, text or input.
- Keep simulation out of release. Never commit local SDK paths, signing keys, APKs, device serials or real account data.

## Validate changes

Use JDK 17 and Android SDK 36. Run from the repository root.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
adb devices
ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest
```

Replace the example serial with a dedicated test emulator. Connected tests clear debug data. Avoid running them on a personal phone. For service changes, also test Home, Back, Recents, screen wake, expiry and service disablement. For PiP changes, verify that the user can dismiss the floating player.

Record what actually ran and distinguish emulator, physical-device and simulated-provider evidence. Update [TESTING.md](TESTING.md) and [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md) when behavior changes.
