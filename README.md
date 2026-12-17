# PlayLog

A game diary for Android: log the games you want to play, are playing or have finished,
rate and review them, build lists, add friends and get recommendations.

Team project for *Application Development for Mobile Computer* (CAU, Fall 2026).

## Team

| Member | Role |
|---|---|
| Yanis Senovic | Authentication and backend CRUD (Firebase) |
| Luc Simon | Game catalog (Steam, GOG, FreeToGame) |
| Alexandre Guillaud | Recommendation algorithm |
| Sami Hamrouni | Frontend and UX (Jetpack Compose) |

## Download the app

[**PlayLog.apk** (v0.2.0)](https://github.com/Yanou54000/PlayLog-CAU/releases/download/v0.2.0/PlayLog.apk),
ready to install on a phone or emulator with Android 14 or later.

## Test account

To try the app without signing up, log in with:

- Username: `prof_demo`
- Password: `patate42`

Log-in only asks for a username and a password, no email.

## Stack

Kotlin · Android Studio · Jetpack Compose (Material 3) · Firebase Authentication ·
Cloud Firestore · Steam Store API + SteamSpy, GOG and FreeToGame (no key needed).

## Setup

1. Open the project in Android Studio.
2. **Firebase**: in the Firebase console, create a project, add an Android app with
   package `com.example.playlog`, enable *Authentication → Email/Password* and
   *Cloud Firestore*. Download `google-services.json` into `app/`.
   Publish the rules from `firestore.rules` (Firestore → Rules).
3. **Catalog**: nothing to set up. The app uses the public Steam Store API, SteamSpy, GOG and FreeToGame,
   which need no key.
4. Run the `app` configuration.

`google-services.json` and `local.properties` are git-ignored: never commit them.
Without `google-services.json` the app builds but shows a "Firebase is not configured" screen.

## Command line

```
./gradlew assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # unit tests (recommendation algorithm, parsing)
./gradlew connectedDebugAndroidTest  # UI tests of every user journey, on a running emulator
```

The UI tests replace Firebase with in-memory data, so they never touch real accounts. They still need
`google-services.json` (without it the app stops on the "Firebase is not configured" screen) and internet,
because games come from the real Steam, GOG and FreeToGame APIs.

If `java` is not found, use Android Studio's JDK:
`export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`.

## Code layout

```
app/src/main/java/com/example/playlog/
  model/           data classes shared by every layer
  data/            repository interfaces + AppContainer
  data/firebase/   Auth, profile, library, reviews, lists, friends (Firestore)
  data/steam/      Steam + SteamSpy catalog client
  data/gog/        GOG catalog client
  data/freetogame/ FreeToGame catalog client (free-to-play PC and browser games)
  recommendation/  our recommendation algorithm
  ui/              Compose screens and navigation
```

## Catalog

Games come from three stores that need no key: Steam (with SteamSpy for ratings), GOG and
FreeToGame (free-to-play PC and browser games such as League of Legends). All three are asked at
once; a store that is down is skipped.

- **Ids** stay an `Int`, so Firestore data does not change: Steam app ids as they are, GOG ids
  (all above a billion) as they are, FreeToGame ids stored negative. `GameSource` reads the store
  from the id.
- **No duplicates**: `TitleMatch` compares names ignoring case, accents, ™/®, punctuation, edition
  words ("Enhanced Edition", "GOTY") and Roman numerals. A game sold in several stores is shown
  once: Steam first, then GOG, and the copy left out fills missing genres and rating.
- Epic Games Store was tried, but its search is behind a Cloudflare challenge.
