# Where the MVP stops

## Live verification

LeetCode's [Use of Services restrictions](https://leetcode.com/terms/) cover processes running while logged out. No permission for this anonymous GraphQL integration was established. The endpoint is unofficial. A passing local contract test cannot demonstrate live access, reliable submission visibility, or permission to use it. Obtain an authorized integration and retest profile validation, recent accepted submissions and throttling before relying on the app for real solves. A public username cannot establish account ownership.

The recent list is bounded. Delayed indexing, private data, schema changes and repeated submissions omitted by the provider can prevent a real solve from appearing. Verification must happen before the day ends. Yesterday's unverified solve does not earn streak credit.

## Device behavior

- A window change is observed after Android starts showing an app. A brief glimpse, notification action, split screen, floating window or picture-in-picture can escape coverage. Test sensitive workflows on the intended device.
- If Android stops the service, no blocking occurs until it reconnects and receives appropriate events. Reopen the target after a reboot or reconnect. Check vendor battery and background restrictions if events stop.
- The device clock and local zone determine the day. Manual changes can alter eligibility. Deep sleep can delay a timer until wake.
- This is voluntary accountability. Settings, disabling accessibility, clearing data and uninstalling must remain available. It is unsuitable for parental control, enterprise enforcement or protecting sensitive information.

## Upgrading existing timers

Use the + and − buttons beside each slider for precise adjustments. Previously selected apps share their existing budget until you tap their limit in Apps and save a separate duration. The new timer counts shared time already used today because earlier versions recorded only a total. Removing and reselecting an individually timed app preserves its usage for the day.

## Installation and recovery

On the Android 16 emulator, explicitly force-stopping the debug package also disabled its accessibility service. The emergency deadline survived. Launch Leetcked again and re-enable the service through Android Settings if it reports access is off. A force-stop differs from routine process reclamation. Debug controls and a simulated clock are for testing only. The release build is unsigned and requires a local signing configuration for installation.
