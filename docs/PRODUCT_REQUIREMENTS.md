# Cab Alert — Product Requirements

## Confirmed product decisions
- Target app: Routematic Employee (`com.routematic.employee`).
- Detection must use both ETA and GPS proximity when reliable, authorized data is available.
- First approaching-alert threshold: 5 minutes.
- Accessibility ETA parsing remains the fallback when a supported tracking integration is unavailable.
- Prevent duplicate alerts for the same trip and alert stage.
- Detect stale GPS timestamps; never present old coordinates as live.
- Support multiple pickup stops and trip-specific state only when the source exposes those fields.

## Detection behaviour
1. Prefer an authorized source for vehicle coordinates, pickup coordinates, trip identity, route and ETA.
2. Independently parse visible ETA from Routematic Employee using the employee-enabled Android accessibility service.
3. Normalize signals with timestamps and source-quality indicators.
4. Trigger the first approaching alert when a reliable ETA reaches 5 minutes or the vehicle crosses a configured proximity boundary.
5. Deduplicate the same trip and alert stage.
6. If signals disagree, show source freshness and avoid presenting uncertain values as live truth.
7. If GPS/API access is unavailable, continue with UI ETA detection and clearly disclose that distance detection is unavailable.

## Endpoint references supplied for investigation
These paths are references from static inspection notes, not verified API contracts:
- `/api/rm/tracking/directions/employee`
- `/api/getTrackingData`
- `/api/rm/emob/trip/waypoints/v1`
- `/api/rm/emob/fixedroute/tripdetail/v1`

Before integration, verify the authorized base URL, authentication, request parameters, response schema, freshness semantics, rate limits and permitted use. Never hardcode credentials, reuse private tokens, bypass access controls or automate protected employee actions.

## Validation requirements
- Verify ETA extraction against actual Employee trip screens.
- Verify GPS distance against timestamped vehicle coordinates and the correct employee pickup point.
- Test stale location, network loss, missing ETA, multiple stops, trip changes, service restart and duplicate events.
- Test notification/accessibility permissions, background behaviour and battery impact on the employee device.

## Scope boundary
Cab Alert is a personal notification companion. Booking, cancellation, employee check-in/check-out, Safe Drop and Silent Panic remain in the official transport app unless separately authorized and explicitly confirmed.
