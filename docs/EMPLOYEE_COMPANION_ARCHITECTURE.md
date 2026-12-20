# Cab Alert — Employee Companion Architecture

## Product boundary
Cab Alert is an employee-side Android companion for the separately installed Routematic Employee app (`com.routematic.employee`). It must not impersonate Routematic, collect employee passwords, reuse private session tokens, bypass access controls, or invoke booking/check-in/checkout/emergency actions.

## Account and Firebase
- Firebase Authentication email/password registration and login.
- Email verification and password reset.
- User profile and Cab Alert data scoped to Firebase Auth UID.
- Reuse the existing Apni Library Firebase project only after verifying project configuration and current rules. No direct Firebase Console mutation access is currently established.
- Cab Alert data uses dedicated collections and must not read/write Apni Library purchases, payments, student records or result-alert data.
- Passwords are managed only by Firebase Authentication, never copied into Firestore.
- Firestore rules must enforce owner UID for every user-owned document.

## User-configurable locations
Each account has three separate editable locations:
1. Home.
2. Routematic configured pickup pin.
3. Actual cab boarding point.

Support GPS capture with explicit permission, draggable/selectable map pin, and manual latitude/longitude. Persist label, coordinates, accuracy/source and update timestamp. Clearly distinguish the Routematic pin from the actual boarding point.

## Trip and pickup sequence
- Trip-specific list of pickup stops.
- Manual sequence editing and reordering is always available.
- Automatic sequence detection is best-effort and only from an authorized, verified source.
- Display source and freshness; permit manual correction/override.
- Never infer a sequence from approximate map pins or stale data.
- When no reliable automatic data exists, use the user's manually configured sequence.

## User-facing modules
1. Overview: next journey, current trip state, pickup/drop, ETA freshness and alert state.
2. My Trips: current/upcoming/past trips, route, assigned vehicle/driver only when provided by an authorized source.
3. Roster: shifts and employee travel schedule only when available through a documented authorized source.
4. Alert Centre: approaching, delay, cancellation, stale-data and trip-completion notifications; delivery history and duplicate suppression.
5. Locations: home, Routematic pickup and actual boarding point management.
6. Pickup Sequence: automatic detection status plus manual stop ordering.
7. Account: registration, login, verification, password reset and sign-out.
8. Preferences: first alert threshold (15 minutes), follow-up stages (5, 3, 1 minutes), sound/vibration, permissions, privacy and battery diagnostics.

## Detection engine
- Vehicle proximity signal requires a documented, authorized vehicle-coordinate feed associated with the employee's active trip and correct pickup stop.
- ETA signal may parse visible Routematic Employee text through Android AccessibilityService, only after the employee explicitly enables it.
- A Routematic pickup ETA must not be silently treated as ETA to the employee's distinct actual boarding point.
- Route-aware ETA should target the actual boarding coordinates and use the trip's confirmed stop sequence when available.
- Never substitute employee-phone GPS for vehicle GPS.
- If signals disagree or are stale, show the discrepancy and avoid claiming a precise live ETA.
- First alert is 15 minutes before estimated arrival at actual boarding point; follow-up stages are 5, 3 and 1 minute. Use stable trip ID + stage for idempotency.

## Required data contract before live GPS
A production adapter must have documented permission and contract for:
- trip identifier and active/cancelled/completed state;
- employee pickup point and pickup-stop identifier;
- vehicle latitude/longitude, coordinate timestamp, accuracy and source;
- update cadence, authentication, rate limits, retention and permitted use.

Reject stale, missing, inaccurate, unassociated or out-of-order location samples. Proposed stale-data handling must be tuned to the real feed cadence. WorkManager is for durable deferred/recovery work, not continuous real-time GPS polling.

## Privacy and security
- Process accessibility text locally; do not persist raw screen text.
- Request only permissions required for a clearly described feature.
- Do not store Routematic credentials or private tokens.
- Minimize location retention and disclose source and retention.
- Keep Firebase data isolated by UID and separate from Apni Library collections.
- No automatic check-in, checkout, cancellation, Safe Drop or Silent Panic.

## Current implementation truth
- Existing Android app has navigation, local ETA parsing/notifications and a GPS proximity evaluator, but the latter is not connected to a live vehicle feed.
- Existing first-alert default in the app is 5 minutes; product decision is now 15 minutes and requires code/config update.
- Firebase email/password auth, user profile, three-location editor, Firestore persistence, pickup-sequence manager and authorized Routematic feed are not yet verified as implemented.
- Trip identity and roster/trip API integration are not implemented.
- GitHub Pages dashboard is a front-end preview with sample data; it is not connected to Routematic or Android app.
- No production-ready live tracking or complete employee app is claimed.
