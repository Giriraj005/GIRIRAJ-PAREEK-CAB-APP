# Cab Alert Firestore rules extension

Project: giriraj-pareek

IMPORTANT:
- This is an additive extension only.
- Do not replace the existing Apni Library rules.
- Insert the match block below inside the existing
  match /databases/{database}/documents { ... } block, immediately BEFORE
  the existing final catch-all:
  match /{document=**} { allow read, write: if false; }
- Existing Apni Library collections and their rules remain unchanged.
- Deploying Firestore rules is a Firebase Console action; this repository change
  does not deploy them.

## Isolated Cab Alert paths

All Cab Alert documents are stored only under:
cabAlertUsers/{authenticatedUid}/locations/{placeId}
cabAlertUsers/{authenticatedUid}/settings/preferences

The authenticated UID in the path must match request.auth.uid. No cross-user reads
or writes are permitted.

```firestore
match /cabAlertUsers/{uid} {
  function isCabAlertOwner() {
    return request.auth != null && request.auth.uid == uid;
  }

  match /locations/{locationId} {
    function validLocationId() {
      return locationId in ['home', 'routematic', 'boarding'];
    }

    function validLocationData() {
      return request.resource.data.keys().hasOnly([
          'uid', 'label', 'latitude', 'longitude',
          'source', 'accuracyMeters', 'updatedAt'
        ])
        && request.resource.data.keys().hasAll([
          'uid', 'label', 'latitude', 'longitude',
          'source', 'accuracyMeters', 'updatedAt'
        ])
        && request.resource.data.uid == uid
        && request.resource.data.label is string
        && request.resource.data.label.size() > 0
        && request.resource.data.label.size() <= 80
        && request.resource.data.latitude is number
        && request.resource.data.latitude >= -90
        && request.resource.data.latitude <= 90
        && request.resource.data.longitude is number
        && request.resource.data.longitude >= -180
        && request.resource.data.longitude <= 180
        && request.resource.data.source in ['manual', 'phone_gps', 'preset']
        && request.resource.data.accuracyMeters is number
        && request.resource.data.accuracyMeters >= 0
        && request.resource.data.accuracyMeters <= 10000
        && request.resource.data.updatedAt is timestamp;
    }

    allow read, delete: if isCabAlertOwner() && validLocationId();
    allow create: if isCabAlertOwner() && validLocationId() && validLocationData();
    allow update: if isCabAlertOwner()
      && validLocationId()
      && resource.data.uid == uid
      && validLocationData();
  }

  match /settings/{settingsId} {
    function validPreferences() {
      return settingsId == 'preferences'
        && request.resource.data.keys().hasOnly([
          'uid', 'pickupSequence', 'alertStages', 'updatedAt'
        ])
        && request.resource.data.keys().hasAll([
          'uid', 'pickupSequence', 'alertStages', 'updatedAt'
        ])
        && request.resource.data.uid == uid
        && request.resource.data.pickupSequence is list
        && request.resource.data.pickupSequence.size() >= 2
        && request.resource.data.pickupSequence.size() <= 20
        && request.resource.data.alertStages == [15, 5, 3, 1]
        && request.resource.data.updatedAt is timestamp;
    }

    allow read, delete: if isCabAlertOwner() && settingsId == 'preferences';
    allow create: if isCabAlertOwner() && validPreferences();
    allow update: if isCabAlertOwner()
      && settingsId == 'preferences'
      && resource.data.uid == uid
      && validPreferences();
  }
}
```

## Data separation

Cab Alert does not read or write any of these Apni Library collections:
users, sessions, books, purchases, paymentOrders, resultAlertRegistrations,
resultAlertSources, resultAlertJobs, notices, student stats, referrals,
payments, or admin records.

The Android app keeps edits locally if Firestore rules have not yet been deployed
or if the network is unavailable. The app must show the sync error and must not
pretend that cloud sync succeeded.
