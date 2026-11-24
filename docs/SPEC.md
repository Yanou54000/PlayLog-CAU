# PlayLog — Specification

PlayLog is a game diary for Android: players log the games they want to play, are
playing or have finished, rate and review them, build lists, follow friends and get
recommendations from our own algorithm.

Course: *Application Development for Mobile Computer* (CAU, Fall 2026, Prof. Youn Kyu Lee).
Team project requirements this spec answers:

| Course requirement | Where PlayLog meets it |
|---|---|
| Login and user management | Firebase Authentication (email + password), profile document per user |
| CRUD on data | Library entries, reviews, lists, friends, profile (all in Cloud Firestore) |
| External APIs allowed, core logic written by the team | Steam Store + SteamSpy for the catalog only; recommendations computed in our own Kotlin code |
| Code managed on GitHub | This repository |

## 1. Team and ownership

| Member | Role | Owns in the code |
|---|---|---|
| Yanis Senovic | Authentication and backend CRUD | `data/firebase/` |
| Luc Simon | Game catalog | `data/steam/` |
| Alexandre Guillaud | Recommendation algorithm | `recommendation/` |
| Sami Hamrouni | Frontend and UX | `ui/` |

## 2. Technology

- **Kotlin**, native Android, built in **Android Studio**. `minSdk 34`.
- **Jetpack Compose + Material 3** for every screen (same toolkit as the course labs).
- **Firebase Authentication** (email/password) and **Cloud Firestore**.
- **Steam Store API + SteamSpy** (no key) for the catalog, called with `HttpURLConnection` and
  parsed with `org.json` (both part of Android, no extra library).
- No ViewModel or navigation library: screens keep their state with `remember` /
  `mutableStateOf`, navigation is a small back stack of `Screen` objects in `MainActivity`.
  This keeps the code at the level of the course.

## 3. Features

### F1 — Sign up and log in
- Sign up: username (3–20 chars, letters, digits, `_`), email, password (6+ chars).
  Username must be unique (checked against Firestore, case-insensitive).
- Log in with email + password. Log out from the Profile screen.
- The session persists: an already logged-in user lands on Home.
- Errors (wrong password, email taken, no network) are shown as text under the form.

### F2 — Search and browse the catalog
- Home shows **popular games** from Steam.
- Search screen: a text field; results appear after pressing search. Each result shows
  cover, name, release year, genres.
- Game detail: cover, name, release date, genres, platforms, Steam user score, description,
  and the PlayLog community reviews for that game.

### F3 — Personal library with status
- On a game detail screen, the user picks a status: **Want to Play**, **Playing**,
  **Completed**, or removes the game from the library.
- Library screen: games grouped by status (one filter chip per status).

### F4 — Ratings, reviews, lists
- Rating: 1 to 5 stars on the game detail screen. Rating a game not yet in the library
  adds it as **Completed**.
- Review: one text review per user per game (create, edit, delete). It carries the rating:
  a game must be rated before it can be reviewed, and changing the rating updates the review.
- Lists: create (name + description), rename / edit description, delete, remove a game from
  the list screen. On the game detail screen, a heart next to the name opens the lists: tap
  one to add or take out the game, or create a new list with the game in it. The heart is
  filled when the game is in at least one list. The Library screen has "My lists" and
  "Create a list" buttons at the bottom.

### F5 — Friends and activity
- Send a friend request by exact username. The other user sees it under "Friend requests"
  and accepts or declines it; the sender can cancel it while it waits. If both users ask
  each other, the second request accepts the first one. Friendship is mutual; either user
  can remove it, for both of them.
- Friends screen shows the requests, the friend list and the friends' recent activity
  (newest first, 30 items): status changes, ratings, reviews.
- On a game page, reviews written by friends come first, with a "Friend" badge.

### F6 — Recommendations (our algorithm)
- Home shows "Recommended for you" with the reason ("Because you like RPG").
- Algorithm described in section 6. Computed on the phone, in our own code.

### F7 — Profile
- Username (read-only after sign-up), favourite genres (chips from the fixed Steam genre
  list). Favourite genres feed the recommender.
- Counters: games in library, reviews written.

## 4. Screens and navigation

```
Login ⇄ SignUp
   │
   ▼
Bottom bar: Home | Search | Library | Friends | Profile
Home    → GameDetail
Search  → GameDetail
Library → GameDetail, Lists → ListDetail → GameDetail
Friends → (activity item) GameDetail
```

`Screen` is a sealed class (`ui/Screen.kt`). `MainActivity` keeps a back stack
(`mutableStateListOf<Screen>`); the system Back button pops it.

UI rules (keep it simple):
- Material 3 components only: `Scaffold`, `TopAppBar`, `NavigationBar`, `Card`,
  `OutlinedTextField`, `Button`, `FilterChip`, `LazyColumn`.
- Every screen handles three states: loading (spinner), error (message + Retry), content.
- Sizes in dp, text from `MaterialTheme.typography`.

## 5. Data

### 5.1 Kotlin models (`model/Models.kt`)
`Game`, `Genre`, `GameStatus`, `LibraryEntry`, `Review`, `GameList`, `ListItem`,
`UserProfile`, `Friend`, `ActivityItem`, `Recommendation`. See the file for fields.

### 5.2 Firestore layout

```
usernames/{usernameLower}        uid   (reserves the name: created once, never changed)
users/{uid}                      username, usernameLower, favoriteGenres[]
users/{uid}/library/{gameId}     gameId, gameName, imageUrl, genres[] (slugs), status, rating, updatedAt
users/{uid}/lists/{listId}       name, description, items[{gameId, gameName, imageUrl}], updatedAt
friendRequests/{fromUid}_{toUid} fromUid, fromName, toUid, toName, status (PENDING | ACCEPTED), createdAt
reviews/{uid}_{gameId}           userId, userName, gameId, gameName, rating, text, createdAt
activities/{autoId}              userId, userName, type, gameId, gameName, detail, createdAt
```

- One review per user per game: the document id is `{uid}_{gameId}`. Removing a game from
  the library deletes its review, because the review carries the rating.
- Usernames are unique: sign-up writes `usernames/{lower}` and `users/{uid}` in one batch, and
  the rules refuse to create an existing `usernames` document or to change a username.
- The email is **not** stored in Firestore (every logged-in user can read `users`); the
  Profile screen reads it from Firebase Auth.
- Activity feed: `whereIn("userId", friendIds)` (max 30 friends per query), sorted on the
  phone, so no composite index is needed.
- Friends are the accepted `friendRequests` where the user is `fromUid` or `toUid` (two
  equality queries, no composite index). Only the two users of a request can read or delete
  it; only the receiver can accept it, and accepting changes nothing but `status`.
- Security rules: `firestore.rules`. A user writes only under `users/{own uid}`, only
  reviews and activities with their own `userId`; every logged-in user can read, except
  friend requests.

### 5.3 Catalog: Steam Store + SteamSpy
RAWG (the first choice) was down in November 2026 (HTTP 522), so the catalog moved to two
public APIs that need no key. Client: `data/steam/SteamCatalogRepository.kt`.
- Popular games: SteamSpy `request=top100in2weeks`, sorted by number of positive reviews.
- Search: Steam `store.steampowered.com/api/storesearch/?term=...` (apps only, no paging).
- Game details: Steam `api/appdetails?appids=...` (name, genres, platforms, release date,
  short description); the rating comes from SteamSpy `request=appdetails`.
- Games by genre (recommendation candidates): SteamSpy `request=genre&genre=...`.
- Rating = share of positive Steam reviews × 5. Covers: Steam header images (460×215).
- Genres are the Steam store genres; slug = lower-case name with dashes (`free-to-play`).

## 6. Recommendation algorithm (`recommendation/Recommender.kt`)

Content-based, on genres. Pure Kotlin, no Android dependency, unit-tested.

1. **Taste profile.** For every library entry, each of its genres gets a weight:
   - rated: `rating − 3` (5★ → +2, 4★ → +1, 3★ → 0, 2★ → −1, 1★ → −2);
   - not rated: Completed +1, Playing +1, Want to Play +0.5.
   Each favourite genre from the profile adds +1.5.
   The result is a map `genre slug → score`.
2. **Candidates.** The app asks SteamSpy for games in the user's top 3 positive genres
   (and popular games when the profile is empty: cold start).
3. **Score.** For a candidate with genres `G`:
   `score = 0.8 × cosine(profile, G) + 0.2 × (rating / 5)`,
   where `G` is a 0/1 vector. Games already in the library are excluded, negative
   genres pull the score down.
4. **Result.** Top 10 by score, each with a reason naming its best-matching genre.

## 7. Plan (team's proposed plan)

| Week | Date | Goal |
|---|---|---|
| W9 | Nov 3 | Proposal presentation |
| W10 | Nov 10 | Wireframes, data structure, GitHub repository |
| W11 | Nov 17 | Authentication and catalog search |
| W12 | Nov 24 | Library, ratings, reviews, lists, friends |
| W13 | Dec 1 | Recommendations, integration, checks |
| W14–W15 | Dec 8 or 15 | Final demo |

## 8. Out of scope

Push notifications, offline mode, comments on reviews, images uploaded by users, iOS.
