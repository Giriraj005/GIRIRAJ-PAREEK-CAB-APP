# Cab Alert — Product Requirements

## Confirmed product decisions (2026-12-20)

### Account and data
- Use Firebase Authentication with email + password for registration and login.
- Include email verification and password reset.
- Store each user's Cab Alert profile and settings in user-scoped Firestore documents.
- Reuse the user's existing Apni Library Firebase project only after its project ID, enabled Authentication providers, Firestore database, and current security rules are verified. No direct Firebase Console access is currently confirmed.
- Keep Cab Alert collections logically separate from Apni Library collections. Do not read or modify purchases, payments, student records, or result-alert data.
- Never store passwords in Firestore. Enforce ownership with Firebase Auth UID and Firestore security rules.

### User-configurable locations
Each user can create, edit, and delete three independent locations:
1. Home location.
2. Routematic configured pickup pin.
3. Actual cab boarding location.

Location entry methods:
- Capture current GPS position after permission and user action.
- Select/move a pin on a map.
- Enter latitude and longitude manually.
- Save a human-readable label and coordinates.
- Validate latitude/longitude and show accuracy/source and last-updated time.
- Do not assume the Routematic pickup pin is the actual boarding point.

### Trip and pickup sequence
- Support multiple pickup stops for each trip.
- Let the user set/reorder the pickup sequence manually.
- Attempt automatic sequence detection only from an accessible, authorized and verified trip source.
- Show the detected sequence and its source/freshness; allow the user to correct it manually.
- If automatic data is unavailable or ambiguous, require/retain manual sequence and never invent a stop order.
- Sequence is trip-specific and can change between trips.

### Alerts and detection
- First approaching alert: 15 minutes before estimated arrival at the user's actual boarding location.
- Follow-up alert stages: 5 minutes, 3 minutes, and 1 minute; optionally a distinct arrived alert.
- Deduplicate each alert stage by stable trip ID.
- Prefer authorized vehicle coordinates associated with the active trip, plus a route-aware ETA to the actual boarding location.
- Visible Routematic ETA parsing through explicitly enabled Android AccessibilityService may remain a fallback, but must not be misrepresented as ETA to the actual boarding point unless the displayed ETA is known to refer to that point.
- Combine ETA and GPS proximity only when each source is verified, fresh, accurate, and associated with the same trip and correct stop.
- Never use employee-phone GPS as a substitute for vehicle GPS.
- Reject stale, inaccurate, out-of-order or unassociated vehicle samples. Do not display old coordinates as live.
- If GPS/API access is unavailable, clearly show that live vehicle tracking is unavailable; continue only with a clearly labelled supported ETA fallback.

## Data model proposal
Use separate top-level collections, each document owned by Firebase Auth UID:
- `cabAlertUsers/{uid}`: display name, email, createdAt, profileUpdatedAt.
- `cabAlertSettings/{uid}`: firstAlertMinutes=15, followUpStages=[5,3,1], notification preferences.
- `cabAlertLocations/{uid}`: home, routematicPickup, actualBoarding objects (label, latitude, longitude, accuracyMeters, source, updatedAt).
- `cabAlertTrips/{tripId}`: ownerUid, date, status, pickupSequence, source, sourceUpdatedAt, manualOverride.
- `cabAlertDevices/{deviceId}`: ownerUid, FCM token and device metadata needed for notifications.
- `cabAlertLogs/{logId}`: ownerUid, tripId, alertStage, eventType, createdAt, delivery status; avoid raw screen text and secrets.

The exact schema and rules must be reconciled with the existing Firebase project before deployment. Do not overwrite existing collections or broad security rules.

## Integration constraints
- Routematic endpoint paths in older notes are unverified references, not API contracts.
- Before any integration, verify authorized base URL, authentication, parameters, response schema, freshness semantics, rate limits and permitted use.
- Never collect Routematic passwords, reuse private session tokens, bypass access controls, or automate protected employee actions.
- No production vehicle GPS integration until an authorized data contract/source is verified.

## Validation and release
- Test registration, email verification, login, password reset and sign-out.
- Test Firestore ownership isolation using two separate test accounts.
- Test location capture, map pin editing, manual coordinates and invalid coordinates.
- Test manual stop ordering and automatic detection fallback/override.
- Test 15, 5, 3, 1 minute alert stages, duplicate suppression, trip change and service restart.
- Test stale GPS, missing ETA, network loss, notification permission, battery saver and device-specific background behaviour.
- Validate with real employee-device Routematic trips; sample data must be labelled as sample.

## Scope boundary
Cab Alert is an employee-side notification companion. It does not replace Routematic and does not perform booking, cancellation, check-in/check-out, Safe Drop or Silent Panic actions.
