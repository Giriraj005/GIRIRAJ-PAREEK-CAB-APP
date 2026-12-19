# Cab Alert — Employee Companion Architecture

## Product boundary
Cab Alert is an employee-side companion for the separately installed Routematic Employee Android app. It must not impersonate Routematic, collect employee passwords, reuse private session tokens, bypass access controls, or invoke booking/check-in/checkout/emergency actions.

## User-facing modules
1. Overview: next journey, current trip state, pickup/drop, ETA freshness and alert state.
2. My Trips: current/upcoming/past trips, route, assigned vehicle/driver when provided by an authorized source.
3. Roster: shifts and employee travel schedule, only when available through a documented authorized source.
4. Alert Centre: approaching, delay, cancellation, stale-data and trip-completion notifications; delivery history and duplicate suppression.
5. Preferences: first alert threshold (default 5 minutes), sound/vibration, quiet hours, permissions, privacy and battery diagnostics.

## Detection engine
The approaching alert uses two independent signals:
- ETA signal: parse the visible Routematic Employee trip screen through Android AccessibilityService, only after the employee explicitly enables it.
- Vehicle proximity signal: consume a documented, authorized vehicle-coordinate feed associated with the employee's active trip and pickup coordinates.

The initial alert condition is ETA <= configured threshold (5 minutes by default) OR an independently validated proximity threshold, with confidence and freshness checks. If both signals disagree, show the discrepancy and do not claim a precise live ETA. Never substitute employee-phone GPS for vehicle GPS.

## Required data contract before live GPS
A production adapter must have documented permission and contract for:
- trip identifier and active/cancelled/completed state;
- employee pickup point and pickup-stop identifier;
- vehicle latitude/longitude, coordinate timestamp, accuracy and source;
- update cadence, authentication, rate limits, retention and permitted use.

Reject stale, missing, inaccurate, unassociated or out-of-order location samples. Proposed initial stale-data rule: display a stale warning when vehicle location is older than 120 seconds; do not generate a proximity alert from stale data. Tune only after the actual source cadence is known.

## Reliability
- Persist alert state per stable trip ID, not a single global boolean.
- Idempotency key: trip ID + alert type + threshold stage.
- Never reset a trip merely because a generic screen phrase appears; prefer explicit trip identity/status. Manual reset is a fallback only.
- Record local diagnostic timestamps and reason codes, not raw screen contents or credentials.
- Handle notification permission denial, Android background restrictions, process death, reboot and battery saver explicitly.
- WorkManager is for durable deferred/recovery work, not continuous real-time GPS polling.
- Use foreground location service only when permitted, necessary, user-visible and supported by the data source.

## Privacy and security
- Process accessibility text locally; do not persist raw screen text.
- Request only permissions required for a clearly described feature.
- Do not store Routematic credentials or private tokens.
- Keep location data to the minimum required and disclose its source and retention.
- No automatic check-in, checkout, cancellation, Safe Drop or Silent Panic.

## Current implementation truth
- Android: basic visible-ETA extraction and local approaching notification exist on the development branch; real-device wording and background reliability still require validation.
- Vehicle GPS: not implemented; authorized vehicle-location source is not yet verified.
- Trip identity and roster/trip API integration: not implemented.
- GitHub Pages dashboard on this branch: interactive front-end preview with explicitly labelled sample data; it is not connected to Routematic or the Android app.
- No production-ready live tracking or complete employee app is claimed.

## Acceptance checklist
- [ ] Confirm ETA parser against actual employee trip screen and accessibility node text.
- [ ] Test 10, 5, 4, 1 and 0 minute ETA values and unrelated duration text.
- [ ] Verify one notification per stable trip and alert stage across app/service restart.
- [ ] Verify trip change, cancellation and completion without false resets.
- [ ] Obtain approved GPS API/data contract and test location age, accuracy and trip association.
- [ ] Verify combined ETA + proximity behaviour when signals agree, disagree or are stale.
- [ ] Test notification permission, background restrictions, battery saver, reboot and device-specific Android behaviour.
- [ ] Test on employee device with real Routematic trip; do not use sample UI as proof of integration.
