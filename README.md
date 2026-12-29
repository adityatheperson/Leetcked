![Leetcked — Solve before you scroll.](docs/leetcked.svg)

<p align="center">
  <img alt="Android 9 and newer" src="https://img.shields.io/badge/Android-9%2B-34D399?style=flat-square" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-A78BFA?style=flat-square" />
  <img alt="Storage" src="https://img.shields.io/badge/Storage-On%20device-FFA116?style=flat-square" />
</p>

**Leetcked pauses distracting Android apps until you solve one LeetCode problem.** Solve on any device, tap **Verify Solution** on your phone, and your selected apps stay unlocked offline until local midnight.

[Build and install](#build-and-install) · [Offline demo](#offline-debug-walkthrough) · [Architecture](ARCHITECTURE.md) · [Testing](TESTING.md) · [Limitations](KNOWN_LIMITATIONS.md)

## A day with Leetcked

| When | What happens |
| --- | --- |
| Morning | Choose immediate blocking or a shared [daily time limit](#give-yourself-time-before-blocking). |
| Time runs out | A blocker offers verification, a way Home and a five-minute emergency pass once per day. |
| You solve | Any accepted submission from today counts. Your verified day appears in your streak and activity calendar. |
| Local midnight | Your allowance resets and a new solve is due. |

> [!IMPORTANT]
> The debug build starts in simulation mode. The live provider uses an unofficial endpoint. Review [LeetCode’s terms](https://leetcode.com/terms/) and use it only with authorization. A public username cannot prove account ownership.

## Build and install

Open this directory in Android Studio and select JDK 17 as the Gradle JDK. Install Android SDK Platform 36, Build Tools 35.0.0 and platform-tools in SDK Manager. Let Studio generate local.properties, or set ANDROID_HOME to the SDK path. The first build needs access to Gradle, Google Maven and Maven Central.

```sh
./gradlew assembleDebug
adb devices
adb -s DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
```

Use the serial listed by adb for an Android 9 or newer phone with USB debugging authorized, or run the app configuration from Android Studio. You can also copy the APK to your phone, open it in Files and allow installation from that source if prompted. Only install packages you trust. A debug APK is debuggable and intended for personal testing. Release and debug use separate app IDs and data directories.

## Try it

1. Launch Leetcked and tap **Get Started**. Use the debug path below for an offline trial. For an authorized integration, enter only a public username and connect. Never enter a password. The username alone cannot prove ownership.
2. Choose one or two nonessential apps in **Apps**. Search by name. Start with an app you can safely leave midway through a task.
3. Open Accessibility Settings. Under downloaded or installed apps, choose Leetcked and enable its service after reviewing Android's disclosure. Return to Leetcked and enable restrictions. On some sideloaded builds Android limits accessibility access. Review App info and your device's restricted settings policy if the switch is unavailable.
4. Open a selected app. Use **Return Home** to leave. To stop blocking, disable restrictions in **Settings** or turn off the service in Android Accessibility settings. Either action should restore normal access.
5. With authorized live access, solve any problem on any device under the configured username, then tap **Verify Solution** on your phone before midnight. A repeat solve counts if the accepted submission appears in today's results. A verified day stays available offline until the next local midnight. Check **Activity** for recorded days.
6. For a temporary exception, choose **Emergency Access**, wait five seconds and confirm. Five minutes of access are available once per local day. This does not earn streak credit.

## Troubleshooting

- **No blocking** — Check the selected package, master switch, service connection, current unlock and emergency timer. Leave and reopen the target. Essential apps are intentionally unavailable.
- **No solve found** — Check the public username, submission status, phone date and timezone. Allow for provider indexing and the verification cooldown. Respect any longer rate-limit message. A connection failure is inconclusive.
- **Reset** — Use Settings to clear local data after confirmation. This removes stored progress. Disable the service separately in Android settings.

See [architecture](ARCHITECTURE.md), [test evidence and checklist](TESTING.md) and [implementation log](PROGRESS.md).

## Offline debug walkthrough

Choose **Use demo username** during connection and finish setup. The debug source starts with no accepted submissions. In **Settings → Development tools**, select an accepted difficulty and verify. Reset today's completion before trying negative cases such as yesterday, no submissions, offline or rate limiting. Advance the simulated day to test expiry without changing the device clock. Reset the bypass separately to repeat emergency tests. The simulated clock and source selection are process-local. Recorded demo history lives in the debug sandbox and survives process death.

The release variant uses the network client. Only use live requests with authorization from the provider. Switching sources inside debug does not turn a simulated completion into proof of a real solve.

## YouTube floating video

When YouTube is selected and locked, Leetcked attempts Back and then Home only while YouTube has focus. A full-screen blocker remains the fallback. A detected PiP player gets a visual cover that lets Android handle dragging and dismissal. Audio may continue. For the strongest protection, choose **Settings → YouTube picture-in-picture** and turn off **Allow picture-in-picture**. Android applies this even on unlocked days.

Android requires broader accessibility window access for PiP metadata. Leetcked matches window IDs to YouTube package events and checks focus, PiP status and bounds. It does not inspect node trees or read screen text. If the service reconnects after a player has already floated, it may lack a matching ID. Close the player and reopen YouTube.

## Give yourself time before blocking

In **Settings → Daily time limit** enter 0–1,440 minutes. Zero keeps immediate blocking. A positive value gives all selected apps one shared daily allowance. Home shows the remaining time. Changing the limit preserves time already spent. Verification unlocks the rest of the day, and the allowance resets at local midnight.

The service estimates use from foreground package events while the screen is interactive and unlocked. It pauses outside selected apps, during emergency access and after verification. Only the current day and total duration are saved, with checkpoints every five seconds and on leaving a session. Abrupt process death can lose the final few seconds. Floating windows, split screen and missing accessibility events may affect the estimate.
