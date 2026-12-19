# Cab Alert — Employee Companion

Cab Alert is an independent Android companion for employees who use the Routematic Employee app.

**Web dashboard preview (demo data only):** https://giriraj005.github.io/GIRIRAJ-PAREEK-CAB-APP/

## Current Android app
Package: `com.giriraj.cabalert`

The native app includes:
- Overview, My Trips, Roster, Alert Centre and Preferences navigation.
- Light and dark appearance settings.
- Routematic Employee package detection and direct launch.
- Accessibility monitoring setup and notification-permission status.
- Visible ETA parsing for relative minutes and clock-style arrival times (12-hour/24-hour), using the phone's local time zone, with a configurable first-alert threshold (5 minutes by default).
- Duplicate alert suppression for the current session; blocked Android notification permissions/channels are not falsely recorded as sent.
- Local rolling history of the latest 20 approaching alerts.
- Stale ETA warning after 120 seconds without a fresh visible reading.
- Branded launcher and notification icons.

## Detection and GPS status
- **ETA parsing:** implemented for supported accessible text patterns; actual wording must be validated against the employee's real trip screen.
- **GPS proximity evaluator:** implemented and unit-tested for Haversine distance, timestamp freshness, coordinate validity and accuracy. It is not connected to a live vehicle feed yet.
- **Dual-signal live detection:** not yet active. It needs an authorized vehicle-coordinate source, the correct pickup point and stable trip association.
- **Trip and roster sync:** not connected. The app deliberately shows unavailable states rather than inventing trip details.

The provisional GPS evaluator defaults (500 m radius, 120-second freshness, 100 m accuracy ceiling) require validation against the authorized location source before production use.

## Build and install
GitHub Actions builds debug and unsigned release APKs. Use the debug APK from the latest successful **Build Cab Alert APK** workflow run for device testing.

See [Installation and device testing](docs/INSTALLATION_AND_DEVICE_TESTING.md).

## Engineering documents
- [Product requirements](docs/PRODUCT_REQUIREMENTS.md)
- [Employee companion architecture](docs/EMPLOYEE_COMPANION_ARCHITECTURE.md)
- [Product status and validation checklist](docs/PRODUCT_STATUS.md)

## Privacy and scope
Cab Alert does not replace Routematic, collect Routematic passwords, or perform booking, cancellation, employee check-in/check-out, Safe Drop or Silent Panic actions. Accessibility text is processed locally and is not uploaded. Live GPS must remain disabled until its source and permitted use are verified.
