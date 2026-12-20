# Cab Alert — Product and Engineering Status

## Product purpose
Cab Alert is an employee-side Android companion for the Routematic Employee app (`com.routematic.employee`). It detects visible arrival ETA text and issues a local notification. It does not replace Routematic.

## Current implementation in this branch
- Native Android app navigation: Overview, My Trips, Roster, Alert Centre, and Preferences.
- Native light/dark appearance preference with separate night resource colours.
- Trips and roster screens explicitly show unavailable states until an authorized data source is connected; no sample trip or fake vehicle data is presented as live.
- Android dashboard showing accessibility-monitoring status, Routematic installation status, notification permission, last captured ETA, and alert state.
- Configurable first-alert threshold exists; current app default is 5 minutes and must be changed to the newly approved 15-minute default.
- Accessibility-based ETA parsing for common arrival/ETA phrases.
- Persistent one-alert-per-trip-session flag so screen refreshes and service restarts do not repeatedly notify.
- Local rolling history of the latest 20 approaching alerts, displayed in Alert Centre.
- Overview and Alert Centre show an ETA freshness warning when the last visible ETA is older than 120 seconds.
- Automatic alert-state reset on explicit trip completion/cancellation phrases, plus a manual reset control.
- Local-only processing of accessibility screen text; no screen text is uploaded.
- Explicit GPS status explaining that vehicle coordinates are not yet connected.

## Not yet implemented or verified
- Vehicle GPS: a pure proximity evaluator is implemented and unit-tested for Haversine distance, stale timestamps, poor accuracy, invalid coordinates and future timestamps. It is NOT connected to a live source. Its 500 m radius, 120-second freshness limit and 100 m accuracy ceiling are provisional defaults pending the authorized feed's real update cadence and user-approved tuning. It still requires a documented, authorized vehicle-location source and the employee's actual pickup coordinates. The employee phone's own GPS is not a substitute for cab GPS.
- Server/API integration: supplied endpoint paths are references only; base URL, authentication contract, parameters, schema, rate limits, and permitted use are not verified.
- Reliable trip identity: the current UI parser cannot guarantee a stable trip ID. The manual reset is available until a legitimate trip identifier or reliable end-of-trip signal is confirmed.
- Multiple pickup stops, route-aware alert stages, and a complete alert history.
- Device-specific background reliability and battery optimization behaviour.

## Alert logic
1. Read visible text only when an accessibility event comes from Routematic Employee.
2. Extract a likely arrival ETA from known patterns.
3. Store the latest ETA and detection time locally.
4. Send one approaching alert when ETA is at or below the configured threshold (5 minutes by default).
5. Keep the alert sent-state across service restarts to avoid duplicates.
6. Reset the alert state only on a recognized trip-end/cancellation phrase or when the employee manually resets it.

## Safety and privacy boundaries
- Do not scrape private credentials, reuse session tokens, bypass access controls, or reverse engineer undocumented live APIs for production access.
- Do not trigger employee check-in, checkout, booking, cancellation, Safe Drop, or Silent Panic actions.
- Accessibility text is processed locally and should not be logged or uploaded.
- GPS alerts must be disabled until the source, freshness, trip association, and pickup coordinate are verified.

## Validation checklist
- [ ] Confirm actual ETA wording on a Routematic Employee trip screen.
- [ ] Test 10, 5, 4, 1, and 0 minute ETA values.
- [ ] Confirm unrelated durations do not trigger an arrival alert.
- [ ] Confirm one alert only across repeated accessibility events and app/service restart.
- [ ] Confirm explicit trip-end phrases reset the session.
- [ ] Confirm manual reset prepares the next trip.
- [ ] Test notification permission denied/granted.
- [ ] Test on the user's Android device with Routematic Employee.
- [ ] Integrate GPS only after receiving a verified, authorized data contract.


## Reliability hardening
- Notification delivery is treated as successful only after Android accepts the notification. If app notifications, the Android 13+ permission, or the alert channel are disabled, or Android rejects posting, Cab Alert does not record the alert as sent; it displays a blocked-delivery monitor state and can retry after permission is restored.
- The web preview builds alert-history rows with DOM nodes and `textContent`, rather than interpolating browser-stored values into `innerHTML`, reducing DOM injection risk from modified local storage.

## Accessibility contrast follow-up
- Updated the light-theme muted text from `#718096` to `#5F6B7A`; measured contrast is approximately 5.01:1 on the light canvas and 5.43:1 on white cards.
- Darkened the light-theme accent blue to `#2852D6`; measured contrast is approximately 5.63:1 on the pale-blue surface and 6.43:1 on white.
- These are source-token calculations, not a full assistive-technology or physical-device accessibility audit.

- Quick-access dashboard rows now respond to Enter and Space as well as pointer activation.

- Tightened clock-time matching so a generic scheduled pickup time is not mistaken for an arrival ETA; explicit ETA/arrival wording is required, with regression tests for unrelated shift times and pickup schedules.


## Product decisions recorded (2026-12-20)
- Approved account method: Firebase email + password, with email verification and password reset.
- Approved location model: each user manages Home, Routematic configured pickup pin, and Actual Boarding Location independently; support GPS capture, map pin editing and manual coordinates.
- Approved pickup sequence: automatic detection when an authorized reliable source exposes it, plus manual editing/reordering and override.
- Approved alert ladder: first alert 15 minutes before arrival at the actual boarding point, then 5, 3 and 1 minute stages.
- These are requirements, not claims of completed implementation. Authentication, Firestore integration, location editor, sequence manager and the live vehicle feed remain unverified/not implemented.
- Existing Apni Library Firebase project reuse is conditional on verifying the actual Firebase project configuration and security rules. Do not alter existing collections or rules without reviewing them.


## Implementation update — Firebase foundation and employee app screens

Implemented on branch `feature/firebase-email-auth` (not yet merged into main):

- Firebase Android app configuration for package `com.giriraj.cabalert`.
- Email/password registration and login, email verification, resend verification, password reset, and sign-out UI.
- Firebase Authentication and Firestore SDK wiring.
- New employee dashboard navigation and saved-place editor.
- Separate Home, Routematic configured pickup, and actual boarding point fields.
- Manual coordinate editing, map handoff, and opt-in phone-GPS capture for saved places.
- Editable pickup sequence, saved locally and queued to the authenticated user's Firestore namespace.
- Staged alert evaluator and service logic for 15, 5, 3, and 1-minute stages, with duplicate-stage suppression and unit tests.
- Additive, UID-scoped Firestore rules extension documented in `docs/FIRESTORE_CAB_ALERT_RULES.md`.

Not yet verified / still blocked:

- Android build and APK artifact for the latest commit are awaiting GitHub Actions.
- Firebase Console Email/Password provider must be enabled by the project owner.
- The additive Firestore rules block must be reviewed and deployed in Firebase Console before cloud reads/writes can succeed. Existing Apni Library rules were not modified.
- Live Routematic trip/roster/vehicle feed is not connected. Accessibility text is only a best-effort visible ETA source; it cannot prove the ETA refers to the actual boarding point.
- No driver GPS is fabricated. Live map tracking remains unavailable until an authorized vehicle feed is identified.
- Multi-device real-time listeners, push notifications, route-aware sequence detection, and device QA remain pending.
