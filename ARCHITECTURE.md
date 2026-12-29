# Leetcked architecture

```text
Compose screens → ViewModel → repository → LeetCodeSource
       ↑                           │          ├─ OkHttp + Kotlin serialization
       │                           │          └─ debug fixtures
       │                           ↓
       │                 DailyVerificationEngine ← Clock + ZoneId
       │                           │
       │                           ↓
       │                    RoomLocalState
       │                     ↙         ↘
       │                 Room        DataStore
       │                     ↘         ↙
       └── StateFlow ← RestrictionManager ← package exclusions
                              ↓
window package → AccessibilityService → accessibility overlay
```

The UI sends actions to the ViewModel and renders state. Android and persistence concerns stay outside the calendar rules. The service and dashboard share the same restriction decision so a verified day can dismiss a blocker without another network call. There is no hosted component.

## Verification

1. A user action checks the public profile or requests recent accepted submissions. LeetCodeGraphQl isolates GraphQL payloads, response decoding, error mapping, timeouts and cancellation. The public profile does not authenticate anyone.
2. For the active account, DailyVerificationEngine first checks persisted credit. It filters invalid and future entries, orders submissions newest first and deduplicates IDs. A solve qualifies from the start of the current local date up to, but excluding, the next date's start. The latter is computed in the local zone, including on daylight saving changes.
3. A successful verification writes the selected submission and completion in a Room transaction. A failed check cannot create credit. Changing the account changes the history stream. An account revision distinguishes multiple connections to the same username.
4. The streak is a run of distinct verified dates ending today or yesterday. Earlier submissions alone earn no credit. The longest run and total use the same date set.

## Storage

| Room table | Key | Purpose |
| --- | --- | --- |
| submissions | username, submissionId | Accepted title, slug, time and available metadata |
| daily_completions | username, localDate | Qualifying ID, submission time, verification time, zone and expiry |
| problems | titleSlug | Reusable problem metadata |
| restricted_apps | packageName | Device-wide selection and date added |
| emergency_bypasses | startedAtEpochMillis | Device-wide local day and expiry |

Preferences DataStore holds username, account revision, enablement, onboarding completion and last successful sync. Neither the database nor DataStore needs a LeetCode credential. Debug uses a separate Android sandbox via the .debug application ID suffix.

## Enforcement and permissions

The service consumes package names on window changes. RestrictionManager combines account history, selections, accessibility status and time into memory. It checks current eligibility again on a target event. A coroutine wakes at the earliest relevant expiry or local midnight. Recomputing from persisted dates avoids requiring exact alarms and allows offline recovery after process death. The emergency interval is tracked separately and never enters streak calculations.

Android binds the service through BIND_ACCESSIBILITY_SERVICE after user consent. The accessibility overlay uses the service's own window capability. It needs no general draw-over-other-apps permission. Package visibility supports the launcher picker and exclusion of essential roles. INTERNET supports the GraphQL client. Installed package names stay on the phone. Android requires the window-content capability to enumerate interactive windows. The service uses metadata only and never requests root nodes, text or a node tree.

For personal installation, review Android's accessibility disclosure before enabling. Store distribution would require separate assessment of the applicable accessibility API policy, disclosure, consent and declaration requirements. No distribution approval is assumed.

### Returning from Recents

Window-state events are delivered without the previous 40 ms coalescing delay. Some launchers can resume an existing task without a fresh window transition. As a fallback, while locked with no visible overlay, the service rechecks a selected package on view focus, click or scroll. It ignores the interaction payload and does not retrieve window content. These events cannot dismiss the blocker. If the system omits the transition, an initial interaction can still reach the target before the fallback responds.
