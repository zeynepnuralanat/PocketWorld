# Pocket World - Location Based City Guide

Ege University, Computer Engineering, Mobile Programming course project.
Kotlin + XML (Fragment, ViewModel, Room, Navigation, Google Maps SDK).

## Quick start

1. Open Android Studio, choose **File > Open** and select this folder (`PocketWorld`). Wait for the Gradle sync.
2. Add your Google Maps API key (see below). The app also works without a key, only the map stays gray.
3. Connect your phone with USB (USB debugging must be on) and press **Run**.
4. On the login screen tap **"Try the demo account"** ("Demo hesapla dene" in Turkish): username `zeynepnur`, password `123456`.

### Sample accounts (the password is `123456` for all of them)

| Username | Name | Content |
|---|---|---|
| `hedera` | Hedera Aşkar | **Admin**: can edit and delete every place, and delete every review (long press) |
| `zeynepnur` | Zeynep Nur Alanat | Art galleries and exhibitions (demo account) |
| `mert` | Mert Akyıldız | Nature |
| `yigit` | Yiğit Çakar | Concerts and music |
| `gorkem` | Görkem Ege Akıncı | Social events |
| `kerem` | Mert Kerem Dalkılınç | Work, hackathon and technology events |
| `zeynepunver` | Zeynep Ünver | Historic places |

The sample data has 7 users and 44 places/events. Some of the cafes, workspaces and events are made up.

## Google Maps API key

1. Go to https://console.cloud.google.com and create a new project.
2. Enable **Maps SDK for Android** in **APIs & Services > Library**.
3. Create a key with **APIs & Services > Credentials > Create credentials > API key**.
4. Add this line to the `local.properties` file in the project folder
   (if there is no such file, copy `local.properties.example` and rename it):

   ```
   MAPS_API_KEY=AIza...your_key
   ```
5. Click **Sync Project** in Android Studio and run the app again.

> Do not add `local.properties` to the zip or git, so your key stays private.

## Screens

| # | Screen | Class |
|---|--------|-------|
| 1 | Login / Register | `ui/auth/AuthFragment` |
| 2 | Explore / Map (main screen) | `ui/explore/ExploreMapFragment` |
| 3 | Place / Event Detail | `ui/detail/PlaceDetailFragment` |
| 4 | Add / Edit Place | `ui/add/AddPlaceFragment` |
| 5 | Saved and Profile | `ui/saved/SavedFragment` |
| + | Nearby (list) | `ui/nearby/NearbyFragment` |
| + | Write a review (bottom sheet) | `ui/detail/AddReviewSheet` |

## Folder structure

```
app/src/main/java/com/pocketworld/app/
├── PocketWorldApp.kt       Application class (database, repositories)
├── MainActivity.kt         Single Activity, bottom navigation, splash screen
├── data/                   Models, Room database, DAOs, repositories, sample data
├── location/               GPS: FusedLocationProvider + classic LocationManager example
├── ui/                     Screens (Fragment + ViewModel in each folder)
│   └── common/             Shared parts: card adapter, poster drawing, intents
└── util/                   Date/time formatting, language, finding addresses (Geocoder)
```

## Tests

There are Robolectric tests in `app/src/test`: data layer, navigation, map pin and screen rotation tests,
and a test that opens all screens and takes screenshots. To run them, right click the `test` folder
in Android Studio and choose **Run Tests**.
