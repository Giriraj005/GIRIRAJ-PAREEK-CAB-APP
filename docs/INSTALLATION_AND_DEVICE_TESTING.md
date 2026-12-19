# Cab Alert — Installation and Device Test Guide

## What this build does
This is a development companion for Routematic Employee. It can read supported visible ETA text through Android Accessibility and issue a local approaching notification. The native app includes Overview, My Trips, Roster, Alert Centre and Preferences screens.

It is not a replacement for Routematic. Live trip/roster sync and vehicle GPS are not connected in this build.

## Install the development APK
1. Open the latest successful **Build Cab Alert APK** workflow run in the repository's Actions tab.
2. Download the `cab-alert-apks` artifact and extract `app-debug.apk`.
3. Transfer the APK to the employee Android phone and install it. Android may ask you to allow installation from the file manager/browser used to open it.
4. Open Cab Alert once.

The release artifact from this workflow is unsigned; use the debug APK for device testing. Do not distribute this build as a production release.

## Enable employee-side ETA monitoring
1. In Cab Alert, open **Settings** and select **Open Accessibility settings**.
2. Find Cab Alert under downloaded/installed accessibility services and enable it.
3. Allow notifications when Android requests permission (Android 13+).
4. Return to Cab Alert and confirm monitoring readiness.
5. Open the official Routematic Employee app.
6. Navigate to the actual active trip/vehicle tracking screen where arrival ETA is visible.
7. Keep the relevant trip screen available long enough for Android to expose its accessible text.
8. Return to Cab Alert Overview or Alert Centre and check the last captured ETA and its freshness.

The first alert threshold defaults to **5 minutes** and can be changed in Preferences.

## What to expect
- ETA parsing supports both clock-style arrival times (for example, 8:30 AM or 20:30) and relative minute text, but only when the relevant text is exposed by Routematic Employee to Android Accessibility. Clock times are converted using the phone's local time zone. If the app renders ETA in an inaccessible custom view, this method may not see it.
- Alert history is stored locally on the device (latest 20 events).
- A reading older than 120 seconds is labelled stale in Cab Alert.
- Trips and Roster show honest unavailable states until an authorized data source is integrated.
- GPS proximity is not live. The pure GPS evaluator is unit-tested, but no vehicle coordinates are currently supplied to it.

## Privacy
- Do not provide your Routematic password to Cab Alert.
- The accessibility service processes supported visible text locally; raw screen text is not uploaded or saved.
- Do not enable a third-party location feed unless its use is authorized and its source, freshness and trip association are verified.

## Device validation checklist
- [ ] Cab Alert installs and opens on the employee phone.
- [ ] Accessibility service can be enabled and remains enabled after app restart.
- [ ] Routematic Employee package is detected.
- [ ] Actual trip ETA is captured with the correct minutes value.
- [ ] First approaching notification appears at or below the configured threshold.
- [ ] Repeated accessibility events do not create duplicate alerts in the same session.
- [ ] Alert history records the event.
- [ ] ETA is marked stale after the freshness window.
- [ ] Battery saver/background restrictions do not stop the service unexpectedly.
- [ ] Real GPS integration is tested only after an authorized vehicle feed is provided.
