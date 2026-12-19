# Cab Alert — Product Requirements

## Confirmed product decisions

- Target application: Routematic Employee Android app, package `com.routematic.employee`.
- Primary detection strategy: use both ETA-based and GPS-distance-based detection when reliable, authorized data is available.
- First approaching-alert threshold: 5 minutes.
- Accessibility-based ETA parsing remains a fallback when a supported tracking integration is unavailable.
- Avoid duplicate notifications for the same trip and alert stage.
- Detect stale GPS/location timestamps and report tracking/network unavailability rather than treating old coordinates as live.
- Support multiple pickup stops and trip-specific state when the source data exposes them.

## Detection behaviour

1. Prefer an authorized, supported source for vehicle location, pickup coordinates, trip identity, route and ETA.
2. Independently parse ETA from the Routematic Employee UI through the configured accessibility service.
3. Normalize both signals with timestamps and source-quality indicators.
4. Trigger the first approaching alert when the reliable ETA reaches 5 minutes or the vehicle crosses a configured proximity boundary.
5. Deduplicate signals for the same trip and alert stage.
6. If the two sources disagree, show source freshness/confidence and avoid presenting stale or uncertain values as live truth.
7. If GPS or API access is unavailable, continue with UI ETA detection and clearly show that distance detection is unavailable.

## Tracking endpoint references supplied for investigation

These are static endpoint path references supplied in project documentation, not verified API contracts:

- `/api/rm/tracking/directions/employee`
- `/api/getTrackingData`
- `/api/rm/emob/trip/waypoints/v1`
- `/api/rm/emob/fixedroute/tripdetail/v1`

Before implementation, verify the authorized base URL, authentication method, request parameters, response schema, freshness semantics, rate limits and permitted use. Do not hardcode credentials, extract or reuse private tokens, bypass access controls, or automate protected employee actions.

## Validation requirements

- Verify ETA extraction against real Employee trip screens.
- Verify GPS distance calculations against timestamped vehicle coordinates and the correct employee pickup point.
- Test stale location, network loss, no ETA, multiple stops, trip changes, service restart and duplicate event scenarios.
- Confirm Android notification and accessibility permissions and background behaviour on the user's device.

## Scope boundary

Cab Alert is a personal notification companion. Booking, cancellation, employee check-in/check-out, Safe Drop and Silent Panic remain in the official transport app unless a separately authorized integration and explicit user confirmation are established.
