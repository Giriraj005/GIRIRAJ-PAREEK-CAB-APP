# Cab Alert PWA — Firebase setup

The Android Firebase config in `CabAlert/app/google-services.json` is not a registered Firebase Web App config. Do not reuse the Android app ID as a Web App ID.

## 1. Register the PWA as a Firebase Web App

1. Open https://console.firebase.google.com/
2. Select project `giriraj-pareek`.
3. Open Project settings → General → Your apps.
4. Select Add app → Web (</>).
5. Give it the name `Cab Alert PWA`. Hosting is not required for this registration.
6. Register the app and copy the complete `firebaseConfig` object.
7. Replace the `firebaseConfig` object at the top of root `app.js` with the exact values from Firebase.

Do not send passwords, service-account JSON, private keys, or OTPs. The web app config is intended for client-side use, but Firestore Security Rules must protect the data.

## 2. Publish Firestore Security Rules

1. In Firebase Console, open Build → Firestore Database → Rules.
2. Paste the contents of the repository root file `firestore.rules`.
3. Publish the rules.

These rules allow access only when the signed-in Firebase UID matches the UID in the `cabAlertUsers/{userId}` document path. All other Firestore paths are denied.

## 3. Enable Email/Password sign-in

1. Open Build → Authentication → Sign-in method.
2. Enable Email/Password.
3. Save.

## 4. Verify before using real personal data

- Create two test accounts.
- Save different test locations in each account.
- Sign out and sign into the other account on the same device.
- Confirm the first account's locations and ETA do not appear.
- Confirm Firestore rules reject attempts to read another UID's path.

Do not consider privacy verified until the rules are published and the two-account isolation test passes.
