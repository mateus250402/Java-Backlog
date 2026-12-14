<h1 align="center">Games Backlog</h1>

<p align="center">
  <strong>Organize, rate and discover the next game worth your time.</strong><br>
  Native, fully local Android app with IGDB search, recommendations, a random pick wheel and tournaments.
</p>

<p align="center">
  <a href="https://github.com/mateus250402/Java-Backlog/releases/download/android-latest/games-backlog.apk">
    <img src="https://img.shields.io/badge/Download%20APK-Android%208.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Download APK">
  </a>
</p>

<p align="center">
  <a href="https://github.com/mateus250402/Java-Backlog/actions/workflows/android.yml"><img src="https://github.com/mateus250402/Java-Backlog/actions/workflows/android.yml/badge.svg" alt="Android build"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.2">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  <img src="https://img.shields.io/badge/Room-SQLite-003B57?logo=sqlite&logoColor=white" alt="Room">
  <img src="https://img.shields.io/badge/minSdk-26-3DDC84?logo=android&logoColor=white" alt="minSdk 26">
  <img src="https://img.shields.io/badge/Spring%20Boot-3.2-6DB33F?logo=springboot&logoColor=white" alt="Spring Boot 3.2">
</p>

<p align="center">
  <a href="README.md">Português</a> · <strong>English</strong>
</p>

<p align="center">
  <a href="#install">Install</a> ·
  <a href="#features">Features</a> ·
  <a href="#widgets">Widgets</a> ·
  <a href="#goty-themes">GOTY themes</a> ·
  <a href="#how-scoring-works">Scoring</a> ·
  <a href="#igdb-api-key">IGDB key</a> ·
  <a href="#faq">FAQ</a> ·
  <a href="#for-developers">Developers</a> ·
  <a href="#pc-web-version">PC version</a>
</p>

> The app's interface is in Brazilian Portuguese. Menu names below are given in Portuguese with a translation.

---

## Screenshots

<p align="center">
  <img src="screenshots/android/backlog.jpg" alt="Backlog" width="250">
  <img src="screenshots/android/backlog-grade.jpg" alt="Backlog grid" width="250">
  <img src="screenshots/android/detalhes.jpg" alt="Game details" width="250">
</p>
<p align="center">
  <img src="screenshots/android/nota-detalhada.jpg" alt="Detailed score" width="250">
  <img src="screenshots/android/adicionar.jpg" alt="Add game" width="250">
  <img src="screenshots/android/para-voce.jpg" alt="For you" width="250">
</p>
<p align="center">
  <img src="screenshots/android/torneio.jpg" alt="Tournament" width="250">
  <img src="screenshots/android/sorteio.jpg" alt="Random pick" width="250">
  <img src="screenshots/android/estatisticas.jpg" alt="Stats" width="250">
</p>

---

## Install

The app ships as an APK straight from GitHub (it is not on the Play Store).

1. On your phone, download **[games-backlog.apk](https://github.com/mateus250402/Java-Backlog/releases/download/android-latest/games-backlog.apk)**. The link always points to the latest version.
2. Open the file. If Android asks, allow **install unknown apps** for your browser or file manager.
3. Open the app, go to **Ajustes** (Settings) and paste your IGDB Client ID and Client Secret ([how to get them](#igdb-api-key)).

To update, you do not need to come back here: on launch the app tells you when a new version is out, downloads it and opens the Android installer (confirm "Install"). You can also check in Settings > Updates. Your games stay.

<p align="center">
  <img src="screenshots/android/atualizacao.jpg" alt="Update available prompt" width="250">
</p>

Requires Android 8.0 or newer.

---

## Features

| | |
|---|---|
| **Backlog** | Cards colored by platform (PlayStation, Xbox, Nintendo, PC and Retro, the latter with a cassette look), unplayed games shown in grayscale. Search as you type, filters and sorting. |
| **Status** | Want to play, Playing, Finished and Platinum, with finish date and hours played. |
| **Simple or detailed score** | A single 0 to 10 score, or six weighted criteria with a performance penalty. [See how it works](#how-scoring-works). |
| **IGDB search** | Cover, genres, release date, critic score, user score and summary. |
| **For you** | Three tabs: Trending, For you (based on your taste) and Acclaimed. |
| **Random pick** | A wheel that picks a game from your queue when you can't decide. |
| **Tournament** | Knockout bracket between games in your queue. The winner is what you play next. |
| **Stats** | Summary, games by platform, score distribution and favorite genres. |
| **Themes** | Light, dark and 13 special themes inspired by Game of the Year winners. |
| **Backup** | Export and restore your whole backlog as a `.json` file. |
| **Compare with a friend** | Open someone else's backup and see your affinity, games in common and what only each of you has. |
| **Import from PC** | Bring the desktop version's `backlog.db` to your phone. |
| **Widgets** | Four compact home screen widgets: Playing now, Random pick, Want to play and Summary. [See below](#widgets). |
| **Check price** | For unfinished games, opens a price search in the browser. |

Everything is stored on the phone. The only external connection is the IGDB API, used for game search and recommendations.

---

## Widgets

| Widget | What it does |
|--------|--------------|
| **Jogando agora** (Playing now) | One line with the game you're playing. Make it taller to see the cover. |
| **Sortear jogo** (Random pick) | Picks a game from "Want to play". Tap the result to open the game. |
| **Quero jogar** (Want to play) | Your queue with cover and platform. Tap a game to open it. |
| **Resumo** (Summary) | Finished, queued, games this year and hours played. |

<p align="center">
  <img src="screenshots/android/widget-jogando.png" alt="Playing now widget" width="400"><br>
  <img src="screenshots/android/widget-sortear.png" alt="Random pick widget" width="400"><br>
  <img src="screenshots/android/widget-resumo.png" alt="Summary widget" width="400"><br>
  <img src="screenshots/android/widget-quero-jogar.png" alt="Want to play widget" width="400">
</p>

---

## GOTY themes

Each theme changes colors, font and icons, and adds effects to the cards. Besides the GOTY themes there is one theme per platform: PC, PlayStation, Xbox, Nintendo and Retro (colors and style only, no logos).

<p align="center">
  <img src="screenshots/android/temas-especiais.jpg" alt="Picking a special theme" width="250">
  <img src="screenshots/android/goty-2026.jpg" alt="Backlog with the GOTY 2026 theme" width="250">
  <img src="screenshots/android/goty-2026-grade.jpg" alt="Grid with the GOTY 2026 theme" width="250">
</p>

| Year | Inspired by | Palette |
|------|-------------|---------|
| 2014 | Dragon Age: Inquisition | Rift green, crimson and gold |
| 2015 | The Witcher 3 | Silver, blood and medallion |
| 2016 | Overwatch | Heroic orange and clear sky |
| 2017 | Zelda: Breath of the Wild | Hyrule fields and Sheikah blue |
| 2018 | God of War | Norse ice and Spartan red |
| 2019 | Sekiro | Sumi-e ink, paper and red |
| 2020 | The Last of Us Part II | Overgrown Seattle |
| 2021 | It Takes Two | Children's book, pink and blue |
| 2022 | Elden Ring | Erdtree gold |
| 2023 | Baldur's Gate 3 | Gold, illithid purple and wine |
| 2024 | Astro Bot | PlayStation blue and bright sky |
| 2025 | Clair Obscur: Expedition 33 | Ivory, petals and gold |
| 2026 | GTA VI | Neon, sunset and turquoise sea |

These themes are fan tributes. Game names belong to their owners.

---

## How scoring works

**Simple:** one score from 0 to 10.

**Detailed:** each criterion gets 0 to 10 and counts with a weight.

| Criterion | Weight |
|-----------|--------|
| Gameplay | 25% |
| Fun | 25% |
| Story | 15% |
| Visuals | 15% |
| Audio | 10% |
| Content | 10% |

A criterion that doesn't apply (say, Story in a racing game) can be marked N/A, and its weight is split among the others.

Performance never adds points, it only subtracts:

| Performance | Penalty |
|-------------|---------|
| No issues | 0 |
| Minor bugs or fps drops | -0.5 |
| Frequent issues | -1.5 |
| Severe (crash, lost save) | -3 |

The final score is rounded to the nearest half point.

---

## IGDB API key

IGDB is free and uses a Twitch account for access.

1. Sign in to [dev.twitch.tv/console](https://dev.twitch.tv/console) with your Twitch account. Twitch requires two-factor authentication on the account.
2. Click **Register Your Application**.
3. Fill in:
   - **Name:** any unique name, for example `games-backlog-yourname`
   - **OAuth Redirect URLs:** `http://localhost`
   - **Category:** Application Integration
   - **Client Type:** Confidential
4. Save, open the new app and copy the **Client ID**.
5. Click **New Secret** and copy the **Client Secret**.
6. In Games Backlog, go to **Ajustes** (Settings) and paste both values.

Without a key, the backlog, scores, random pick and tournament still work. Only search and recommendations are off.

---

## FAQ

**Android blocked the install. Now what?**
This happens with any APK downloaded outside the Play Store. When the warning shows up, tap **Settings** and turn on **Allow from this source** for the app you used to open the file (browser or file manager). Then go back and install.

**Play Protect says the app is unknown.**
That's because it didn't come through the Play Store. Tap **More details**, then **Install anyway**. All the source code is in this repository.

**Will I lose my games when I update?**
No. Installing the new APK over the old one keeps your data. Uninstalling does erase everything, so export a `.json` backup first.

**Does my data go to a server?**
No. It stays on the phone. IGDB only receives your search terms.

**I already use the PC version. Can I bring my games?**
Yes. Copy `backlog.db` (in `~/.games-backlog/` on Linux and macOS, or `C:\Users\<you>\.games-backlog\` on Windows) to your phone and use **Ajustes > Importar do PC** (Settings > Import from PC).

**The app crashed.**
Open **Ajustes > Diagnóstico** (Settings > Diagnostics) to see the error log and attach it when you open an issue.

---

## For developers

### Android stack

| Layer | Technology |
|-------|------------|
| Language | Kotlin 2.2 |
| UI | Jetpack Compose, Material 3 |
| Local database | Room (SQLite) |
| Preferences | DataStore |
| Widget | Glance |
| Network | Own HTTP client in the `core` module, IGDB v4 via Twitch OAuth |
| Build | Gradle (Kotlin DSL), R8 on release |
| CI | GitHub Actions |

### Structure

```
android/
├── core/   Pure Kotlin logic with no Android dependency: filters, recommendations,
│           tournament, scoring, IGDB queries and parser. Tested with JUnit.
└── app/    Room, DataStore, ViewModels, Compose screens, themes and widget.
```

Keeping the logic in `core` means it can all be tested on the JVM, no emulator needed.

### Run locally

```bash
git clone https://github.com/mateus250402/Java-Backlog.git
cd Java-Backlog/android
./gradlew :core:test            # logic tests
./gradlew :app:assembleRelease  # APK in app/build/outputs/apk/release/
```

Or open the `android/` folder in Android Studio and run the `app` configuration.

### How recommendations work

1. The app analyzes the genres and themes of the games in your backlog.
2. Each genre or theme gets a weight: `log2(count + 1) × 3 + average score × 1.2`.
3. IGDB is queried for well-rated games with those genres and themes.
4. Games you already own, ones you dismissed, DLCs and bundles are removed.
5. Candidates are scored against your profile and the best show up under **For you**.

### Releases

On every push touching `android/`, the [`android.yml`](.github/workflows/android.yml) workflow runs the tests, builds the release APK and publishes it:

| Branch | Release | Link |
|--------|---------|------|
| `main` | `android-latest` | [games-backlog.apk](https://github.com/mateus250402/Java-Backlog/releases/download/android-latest/games-backlog.apk) |
| others | `android-preview` (preview) | [games-backlog.apk](https://github.com/mateus250402/Java-Backlog/releases/download/android-preview/games-backlog.apk) |

The APK is always signed with the same key, so each version installs over the previous one.

---

## PC (web) version

The project started as a web app that runs on your own computer and opens in the browser. It still lives at the root of this repository.

<p align="center">
  <img src="screenshots/backlog.png" alt="Backlog on PC" width="400">
  <img src="screenshots/recommendation.png" alt="Recommendations on PC" width="400">
</p>

<details>
<summary>More PC screenshots</summary>
<p align="center">
  <img src="screenshots/backlog2.png" alt="Backlog on PC" width="400">
  <img src="screenshots/add-game.png" alt="Add game on PC" width="400">
  <img src="screenshots/tournament-select.png" alt="Tournament selection on PC" width="400">
  <img src="screenshots/tournament.png" alt="Tournament on PC" width="400">
</p>
</details>

**Stack:** Java 21, Spring Boot 3.2, Thymeleaf, HTMX 1.9, Bootstrap 5.3, SQLite (JdbcTemplate) and IGDB via WebClient.

**Run** (needs [JDK 21](https://adoptium.net/)):

```bash
git clone https://github.com/mateus250402/Java-Backlog.git
cd Java-Backlog
./gradlew bootRun
```

The browser opens at `http://localhost:8080` on its own. The database is created at `~/.games-backlog/backlog.db`, and the IGDB key is set at `/api-config`.

```
src/main/java/com/gamesbacklog/
├── controller/   MVC routes (backlog, games, recommendations, tournament, login)
├── service/      Business rules, Twitch OAuth and recommendations
├── repository/   Plain SQL with JdbcTemplate
├── client/       IgdbClient (WebClient)
└── model/, dto/, util/
```

---

## Origin

Games Backlog started in [Haskell](https://github.com/mateus250402/games-backlog) (Scotty, Lucid and sqlite-simple), was rewritten in Java with Spring Boot, and then got the native Android app.

---

## Roadmap

Ideas for upcoming versions:

- [ ] A special theme for every new Game of the Year
- [ ] English app interface
- [ ] Optional sync between phone and PC

---

<p align="center">
  Made by <a href="https://github.com/mateus250402">Mateus Cardoso Oliveira</a>
</p>
