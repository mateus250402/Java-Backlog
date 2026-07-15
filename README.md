<h1 align="center">🎮 Games Backlog</h1>

<p align="center">
  <strong>Organize, rate, and discover your next favorite game.</strong><br>
  <em>A modern web application for managing your personal video game collection.</em>
</p>

<p align="center">
  <a href="#-features">Features</a> •
  <a href="#-tech-stack">Tech Stack</a> •
  <a href="#-getting-started">Getting Started</a> •
  <a href="#-project-structure">Structure</a> •
  <a href="#-architecture">Architecture</a>
</p>

---

## 📸 Screenshots

<p align="center">
  <img src="screenshots/backlog.png" alt="Backlog" width="400">
  &nbsp;&nbsp;
  <img src="screenshots/backlog2.png" alt="Backolog2" width="400">
</p>

<p align="center">
  <img src="screenshots/add-game.png" alt="Add Game" width="400">
  &nbsp;&nbsp;
  <img src="screenshots/recommendation.png" alt="Recommendations" width="400">
</p>

<p align="center">
  <img src="screenshots/tournament-select.png" alt="Login" width="400">
   &nbsp;&nbsp;
  <img src="screenshots/tournament.png" alt="Tournament" width="400">
</p>

---

## ✨ Features

| Feature | Description |
|---------|-------------|
| 🎮 **Backlog Management** | Add, edit, delete, filter, and sort your entire game collection |
| 🔍 **IGDB Search** | Real-time autocomplete game search powered by IGDB v4 API with cover art |
| 🤖 **Smart Recommendations** | Personalized suggestions based on your genre/theme preferences and play history |
| ⚔️ **Tournament Mode** | "What should I play?" bracket-style battles to decide your next game |
| 🏆 **Platinum Tracking** | Trophy badges and dedicated status for 100% completionists |
| 🎨 **Platform-Colored Cards** | Visual differentiation: PlayStation (blue), Nintendo (red), Xbox (green), PC (gray) |
| 📈 **Trending Games** | Discover popular recent titles directly from IGDB |
| 📱 **Responsive Design** | Seamless experience across desktop, tablet, and mobile |
| 🚀 **Auto-Browser Launch** | Opens in your browser automatically on startup |
| 🔐 **Password Recovery** | Secure local-only password reset (restricted to localhost) |

---

## 🛠 Tech Stack

| Layer | Technology |
|-------|-----------|
| **Language** | Java 21 |
| **Framework** | Spring Boot 3.2.5 |
| **Web** | Spring Web MVC |
| **Template Engine** | Thymeleaf |
| **HTTP Client** | Spring WebClient (reactive) |
| **Database** | SQLite via JdbcTemplate |
| **Session** | Spring Session + HttpSession |
| **Auth Hashing** | SHA-256 via `java.security.MessageDigest` |
| **Frontend CSS** | Bootstrap 5.3 (CDN) |
| **Frontend JS** | HTMX 1.9 (CDN) |
| **Build Tool** | Gradle 8.7 (Kotlin DSL) |
| **Testing** | JUnit 5 + Mockito |
| **External API** | IGDB v4 via Twitch OAuth2 |

---

## 🚀 Getting Started

### Prerequisites

- **Java 21** (JDK) — [Download](https://adoptium.net/)
- No database setup required — SQLite is auto-created on first run

### Installation

```bash
git clone https://github.com/mateus250402/Java-Backlog.git
cd Java-Backlog
```

### Run

```bash
./gradlew bootRun
```

The application opens automatically at **http://localhost:8080/**

### IGDB API Setup

The game search and recommendation features require an IGDB API key (free via Twitch):

1. Go to [Twitch Developer Console](https://dev.twitch.tv/console/apps)
2. Create a new application and copy the **Client ID** and **Client Secret**
3. Navigate to **/api-config** in the app
4. Enter your credentials — the app validates and saves automatically

> 💡 Without API keys, you can still use the backlog, tournament, and manual game management features.

---

## 📁 Project Structure

```
src/main/java/com/gamesbacklog/
├── GamesBacklogApplication.java          # Entry point + auto-browser launch
├── config/
│   └── GlobalModelAttributes.java        # @ControllerAdvice (API status)
├── controller/
│   ├── IndexController.java              # GET /
│   ├── AuthController.java               # /login, /register, /logout
│   ├── ForgotPasswordController.java     # /forgot-password (localhost only)
│   ├── ConfigController.java             # /api-config
│   ├── BacklogController.java            # /backlog, /edit/{id}, /delete/{id}
│   ├── GameController.java               # /add, /game-selection, /confirm
│   ├── RecommendationController.java     # /recomend, /ignore-recomend
│   └── TournamentController.java         # /tournament, /tournament/start, /tournament/vote
├── service/
│   ├── AuthService.java                  # SHA-256 hashing, register, authenticate
│   ├── IgdbAuthService.java              # Twitch OAuth2, token lifecycle
│   ├── GameService.java                  # Game CRUD + IGDB search + metadata fetch
│   └── RecommendationService.java        # Preference analysis + recommendation algorithm
├── repository/
│   ├── GameRepository.java               # SQLite: games table
│   ├── UserRepository.java               # SQLite: users table
│   └── IgnoredRecommendationRepository.java  # SQLite: ignored_recommendations table
├── model/
│   ├── Game.java                         # Immutable game record
│   ├── User.java                         # Immutable user record
│   ├── GameResult.java                   # IGDB API response record
│   └── RecommendationCriteria.java       # Criteria + StatEntry records
├── dto/
│   ├── LoginForm.java
│   ├── RegisterForm.java
│   └── GameForm.java
├── client/
│   └── IgdbClient.java                   # WebClient → IGDB v4 API
└── util/
    ├── FormatUtil.java                   # removeAccents, timestampToYear
    └── GameFilterUtil.java               # filterGames, sortGames
```

---

## 🏗 Architecture

### Backend

```
Controller → Service → Repository → SQLite
     ↑
  WebClient → IGDB API
```

- **Controllers** handle HTTP requests and return Thymeleaf view names
- **Services** encapsulate business logic (recommendation algorithm, auth, game search)
- **Repositories** use `JdbcTemplate` with raw SQL (no ORM) for full SQLite control
- **WebClient** makes reactive HTTP calls to IGDB v4 API with automatic token refresh

### Frontend

The UI is built with **server-side rendering** (Thymeleaf) enhanced with **HTMX** for partial page updates — no JavaScript framework, no SPA complexity.

- **HTMX** powers autocomplete search, real-time backlog filtering, tournament battles, and inline edit/delete
- **Bootstrap 5** provides responsive grid, cards, modals, and components
- **Platform-colored cards** use CSS custom properties for visual differentiation

### Database

Three SQLite tables (auto-created at `~/.games-backlog/backlog.db`):

```sql
users                -- id, email, password_hash
games                -- id, user_id, title, score, platform, cover_url,
                       -- jogado, platinado, genres, themes
ignored_recommendations  -- id, user_id, title
```

---

## 🧠 How the Recommendation Algorithm Works

```
Your Backlog → Analyze Genres/Themes → Rank Preferences → Query IGDB → Score & Filter → Results
```

**Step-by-step:**

1. **Analyze** — Process all games in your backlog to compute genre/theme frequency and average scores
2. **Rank** — Weight each genre/theme using: `log₂(count + 1) × 3 + avgScore × 1.2`
3. **Query IGDB** — Two parallel queries:
   - *Personalized*: Top-rated games (rating ≥ 70) matching your preferred genres/themes
   - *Trending*: Recent popular games (last 2+ years) with 10+ ratings
4. **Filter** — Remove games you already own, ignored recommendations, DLCs, bundles, and Android-only titles
5. **Score** — Rate each candidate against your preference weights, take the top 30, shuffle, and display 21 personalized + 18 trending

---

## ⚔️ Tournament Mode

Can't decide what to play next? Let the tournament decide:

1. **Select** — Pick unplayed games from your backlog (or use "Random Pick" with the slot machine animation)
2. **Battle** — Head-to-head matchups: choose the winner of each pair
3. **Progress** — Watch the bracket narrow down with an animated progress bar
4. **Victory** — The final champion is revealed with a celebration screen: *"You should play this today!"*

---

## 🔄 Backlog Filters

| Filter | Options |
|--------|---------|
| **Search** | Real-time text search (HTMX-powered, 300ms debounce) |
| **Platform** | All / PC / PlayStation / Xbox / Nintendo |
| **Status** | Want to Play / Played / Platinumed |
| **Sort** | Recent (newest first) / Alphabetical / Score (highest first) |

---

## 📦 Build Commands

```bash
./gradlew build      # Build the project
./gradlew bootRun    # Run the application
./gradlew test       # Run tests
```

---

## 🐸 Haskell Origin

This project is a faithful Java/Spring Boot translation of the original Haskell [games-backlog](https://github.com/mateus250402/games-backlog) project by **Mateus Cardoso Oliveira** (UFSM — Sistemas de Informação).

The Java version preserves the exact same features, visual identity, and HTMX-powered frontend while adding new capabilities like runtime API configuration and tournament mode.

| Feature | Haskell | Java |
|---------|---------|------|
| Web Framework | Scotty | Spring Boot 3.2.5 |
| Templating | Lucid | Thymeleaf |
| Database | sqlite-simple | JdbcTemplate |
| HTTP Client | http-conduit | Spring WebClient |
| Auth | SHA-256 + Base64 (crypton) | SHA-256 (java.security) |
| Frontend | Bootstrap 5 + HTMX 1.9 | Bootstrap 5 + HTMX 1.9 |
| Port | 3000 | 8080 |

---

## 📄 License

Distributed under the MIT License. See `LICENSE` for more information.

---

<p align="center">
  Built with ❤️ using Java, Spring Boot, and the magic of HTMX
</p>
