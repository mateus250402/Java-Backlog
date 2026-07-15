# AGENTS.md — Games Backlog (Java / Spring Boot)

## Contexto do Projeto

Este repositório contém a **tradução para Java** do projeto Haskell `games-backlog`.
O código-fonte original está em `/home/nico/Documents/GitHub/games-backlog/`.

**LEIA TAMBÉM:** `/home/nico/Documents/GitHub/games-backlog/AGENTS.md` para a arquitetura do projeto original, mapeamento de módulos e funcionalidades completas.

---

## Stack Tecnológica

| Camada         | Tecnologia                                     |
|----------------|------------------------------------------------|
| Linguagem      | Java 21                                        |
| Framework      | Spring Boot 3.x                                |
| Web            | Spring Web MVC (annotations)                   |
| Template       | Thymeleaf (preservar Bootstrap 5 + HTMX 1.9)   |
| Banco          | Spring JDBC (JdbcTemplate) + SQLite (via JDBC driver) |
| HTTP Client    | Spring WebClient                               |
| Session        | Spring Session + HttpSession + Cookies         |
| Auth           | SHA256 via `java.security.MessageDigest`        |
| Build          | Gradle Kotlin DSL                              |
| Testes         | JUnit 5 + Mockito + Spring Boot Test           |

---

## Estrutura de Diretórios (alvo)

```
Java-Backlog/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat
├── gradle/wrapper/
├── src/
│   ├── main/
│   │   ├── java/com/gamesbacklog/
│   │   │   ├── GamesBacklogApplication.java        # @SpringBootApplication
│   │   │   ├── config/
│   │   │   │   ├── WebConfig.java                   # View resolvers, static resources
│   │   │   │   └── SessionConfig.java               # Spring Session config
│   │   │   ├── controller/
│   │   │   │   ├── IndexController.java             # GET /
│   │   │   │   ├── AuthController.java              # /login, /register, /logout
│   │   │   │   ├── BacklogController.java           # /backlog, /edit/:id, /delete/:id
│   │   │   │   ├── GameController.java              # /add, /game-selection, /confirm
│   │   │   │   ├── RecommendationController.java    # /recomend, /ignore-recomend, /migrate-metadata
│   │   │   │   └── TournamentController.java        # /tournament, /tournament/start, /tournament/vote
│   │   │   ├── service/
│   │   │   │   ├── GameService.java                 # CRUD + filtros
│   │   │   │   ├── AuthService.java                 # hash + autenticação
│   │   │   │   ├── RecommendationService.java       # lógica de recomendação + stats
│   │   │   │   └── TournamentService.java           # lógica do torneio
│   │   │   ├── repository/
│   │   │   │   ├── GameRepository.java              # SQLite: games
│   │   │   │   ├── UserRepository.java              # SQLite: users
│   │   │   │   └── IgnoredRecommendationRepository.java
│   │   │   ├── model/
│   │   │   │   ├── Game.java                        # record (id, title, score, platform, coverUrl, played, platinumed, genres, themes)
│   │   │   │   ├── User.java                        # record (id, email, passwordHash)
│   │   │   │   ├── GameResult.java                  # IGDB API result (name, platforms, year, coverUrl, genres, themes)
│   │   │   │   └── RecommendationCriteria.java      # criteria for API call
│   │   │   ├── dto/
│   │   │   │   ├── LoginForm.java
│   │   │   │   ├── RegisterForm.java
│   │   │   │   └── GameForm.java
│   │   │   └── client/
│   │   │       └── IgdbClient.java                  # WebClient -> IGDB v4 API
│   │   │   └── util/
│   │   │       ├── FormatUtil.java                  # parseFormData, timestampToYear, removeAccents
│   │   │       └── GameFilterUtil.java              # filterGames
│   │   └── resources/
│   │       ├── application.properties               # spring.datasource.url, server.port
│   │       ├── schema.sql                           # CREATE TABLE IF NOT EXISTS
│   │       ├── static/
│   │       │   └── css/
│   │       │       └── style.css
│   │       └── templates/
│   │           ├── index.html
│   │           ├── login.html
│   │           ├── register.html
│   │           ├── backlog.html
│   │           ├── add-game.html
│   │           ├── game-selection.html
│   │           ├── confirm.html
│   │           ├── recommendation.html
│   │           ├── tournament.html
│   │           ├── winner.html
│   │           └── fragments/
│   │               ├── game-card.html
│   │               ├── edit-modal.html
│   │               ├── navbar.html
│   │               └── recommendation-card.html
│   └── test/
│       └── java/com/gamesbacklog/
│           ├── service/
│           │   ├── GameServiceTest.java
│           │   └── AuthServiceTest.java
│           └── client/
│               └── IgdbClientTest.java
```

---

## Build, Run e Test

```bash
# Build
./gradlew build

# Run
./gradlew bootRun
# Abrir http://localhost:8080/

# Test
./gradlew test
```

---

## Regras e Convenções

### Gerais
- **Não adicione comentários no código** (exceto JavaDoc público quando necessário)
- Use **records** para modelos imutáveis (`model/`)
- Use **records** para DTOs de formulário
- Injeção de dependência via **construtor** (nunca `@Autowired` em campo)
- Prefira `var` para tipos óbvios do lado direito
- Mantenha o **mesmo visual** do projeto original (Bootstrap 5 + HTMX 1.9)
- Todo template Thymeleaf deve ser autocontido (HTML válido)

### Controller
- Anotar com `@Controller` (não `@RestController`)
- Retornar `String` para nome da view Thymeleaf
- Usar `Model` para passar atributos
- Métodos POST que retornam HTML parcial para HTMX usam `@ResponseBody`
- Mapear breadcrumbs: `/add`, `/confirm`, `/game-selection`, `/backlog`, etc.

### Service
- Anotar com `@Service`
- Lógica de negócio isolada dos controllers
- Chamadas à API IGDB no `IgdbClient` (WebClient), nunca no service

### Repository
- Usar `JdbcTemplate` com SQL nativo (mesma abordagem do Haskell original com `sqlite-simple`)
- Não usar Spring Data JDBC (SQLite não tem Dialect suportado)
- Injetar `JdbcTemplate` via construtor no repository/service
- Gerenciar transações com `@Transactional`

### Database (SQLite)
- Configurar em `application.properties`: `spring.datasource.url=jdbc:sqlite:backlog.db`, `spring.datasource.driver-class-name=org.sqlite.JDBC`
- Usar `JdbcTemplate` para SQL nativo (NÃO usar `spring-boot-starter-data-jdbc` — SQLite não tem Dialect no Spring Data)
- `spring.sql.init.mode=never` (o banco já existe, copiado do projeto Haskell)
- Tabelas: `users`, `games`, `ignored_recommendations` (mesmo schema do Haskell)

### Session
- Spring Session com HttpSession padrão (cookie-based)
- Armazenar `userId` na sessão após login
- Interceptor para verificar autenticação nas rotas protegidas
- Logout: invalidar sessão

### IGDB Client
- Spring WebClient configurado com base URL `https://api.igdb.com/v4/`
- Headers: `Client-ID`, `Authorization: Bearer <token>`
- Métodos: `searchMultipleGames()`, `searchRecommendations()`
- Token fixo (igual ao do projeto original: `ow6kyy3nm5a51hud2b940pu4nupcb5`)

### Testes
- JUnit 5 + Mockito para unit tests
- Spring Boot Test (`@WebMvcTest`, `@DataJdbcTest`) para integração
- Cobrir: filtros de jogos, hash de senha, parsing de form, lógica de recomendação
- SQLite em memória para testes de repositório

### Frontend (Thymeleaf)
- Preservar **exatamente** o HTML gerado pelo Lucid (classes Bootstrap, estrutura HTMX)
- Cada template corresponde a uma página Haskell `Pages/*.hs`
- Fragmentos: `game-list.html` incluído via `th:replace` no backlog; modal de edição inline no `backlog.html`
- Scripts HTMX e Bootstrap CDN mantidos
- Custom CSS do original mantido inline (no `backlog.html`)
- Para estilos de card (cor de fundo/borda baseada na plataforma), usar `th:with` para computar variáveis locais e `th:style` para aplicar — evitar `${}` aninhado no `th:style` (causa SpelParseException); computar styleString no `th:with` e referenciar como `${cardStyle}`

---

## Progresso Atual

### ✅ Concluído
- Setup do projeto (Gradle, application.properties, GamesBacklogApplication)
- Navbar + modal de configuração da API
- Páginas: index, register, login, forgot-password
- AuthService (hash SHA256, register, authenticate)
- IgdbAuthService (Twitch OAuth, token management)
- ForgotPasswordController (restrito a localhost)
- Backlog completo com:
  - `Game.java` (record)
  - `GameRepository.java` (JdbcTemplate CRUD)
  - `GameFilterUtil.java` (filtros + ordenação)
  - `BacklogController.java` (GET /backlog, POST /edit/{id}, POST /delete/{id} — HTMX-aware)
  - `backlog.html` (página completa: filtros HTMX, grid de cards, modal de edição inline)
  - `fragments/game-list.html` (fragmento HTMX para re-renderização parcial)
- Add Game (busca IGDB com autocomplete HTMX):
  - `GameResult.java` (model)
  - `FormatUtil.java` (removeAccents, timestampToYear)
  - `IgdbClient.java` (WebClient -> IGDB v4 API)
  - `GameService.java` (searchGames, saveGame)
  - `GameForm.java` (dto)
  - `GameController.java` (GET /add, GET /game-selection, GET /confirm, POST /confirm)
  - `add-game.html` (busca HTMX + modal inline)
  - `game-selection.html` (grid de resultados IGDB + OOB swap modal)
  - `confirm.html` (preview + form de confirmação)
- Recommendation completo com:
  - `RecommendationCriteria.java` (record: genreStats, themeStats, minYear, maxYear)
  - `RecommendationService.java` (processStats, rankByPreference, calculateMatchScore, isNewGame, isAndroidOnly, shuffleList, getRecommendations)
  - `IgnoredRecommendationRepository.java` (insert, findTitlesByUserId)
  - `IgdbClient.searchRecommendations()` (3 chamadas IGDB: personalized, trending, top-rated)
  - `RecommendationController.java` (GET /recomend, POST /recomend, POST /ignore-recomend, GET /migrate-metadata)
  - `recommendation.html` (página com 3 seções: Em Alta, Recomendados, Aclamados)
  - `fragments/recommendation-card.html` (card com ignore, cover, badges, YouTube link, stretched-link)

### 🔄 Em Andamento
- Próximo: Página Tournament (torneio de jogos)

### Pipeline de Criação (Ordem Recomendada)

1. **Setup do projeto**: Gradle Kotlin DSL, dependencies, application.properties ✅
2. **Config**: WebConfig, SessionConfig, schema.sql
3. **Model + Repository**: Game, User, GameRepository (JdbcTemplate), UserRepository (JdbcTemplate), IgnoredRecommendationRepository (JdbcTemplate) ✅
4. **Util**: FormatUtil, GameFilterUtil ✅
5. **IGDB Client**: IgdbClient (WebClient) ✅
6. **Service**: GameService, AuthService, RecommendationService ✅
7. **Thymeleaf Templates**: navbar → index → login → register → backlog + fragments → add-game + modal → game-selection → confirm → recommendation + fragments ✅
8. **Controller**: Index → Auth → Backlog → Game → Recommendation ✅
9. **Testes**: AuthServiceTest → GameServiceTest → IgdbClientTest
10. **Verificação**: build, run, test, comparar visual com original

---

## Dependências Gradle (build.gradle.kts)

```kotlin
plugins {
    java
    id("org.springframework.boot") version "3.2.5"
    id("io.spring.dependency-management") version "1.1.4"
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.session:spring-session-core")
    implementation("org.xerial:sqlite-jdbc:3.45.3.0")
    implementation("com.fasterxml.jackson.core:jackson-databind")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.mockito:mockito-core")
}
```
