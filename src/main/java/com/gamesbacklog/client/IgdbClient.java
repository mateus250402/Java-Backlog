package com.gamesbacklog.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gamesbacklog.model.GameResult;
import com.gamesbacklog.model.RecommendationCriteria;
import com.gamesbacklog.service.IgdbAuthService;
import com.gamesbacklog.service.RecommendationService.WeightedEntry;
import com.gamesbacklog.util.FormatUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class IgdbClient {

    private static final Logger log = LoggerFactory.getLogger(IgdbClient.class);
    private static final String IGDB_BASE_URL = "https://api.igdb.com/v4/games";

    private static final Map<String, String> GENRE_MAP = Map.ofEntries(
        Map.entry("Point-and-click", "2"), Map.entry("Fighting", "4"), Map.entry("Shooter", "5"),
        Map.entry("Music", "7"), Map.entry("Platform", "8"), Map.entry("Puzzle", "9"),
        Map.entry("Racing", "10"), Map.entry("Real Time Strategy (RTS)", "11"),
        Map.entry("Role-playing (RPG)", "12"), Map.entry("Simulator", "13"),
        Map.entry("Sport", "14"), Map.entry("Strategy", "15"),
        Map.entry("Turn-based strategy (TBS)", "16"), Map.entry("Tactical", "24"),
        Map.entry("Hack and slash/Beat 'em up", "25"), Map.entry("Quiz/Trivia", "26"),
        Map.entry("Pinball", "30"), Map.entry("Adventure", "31"), Map.entry("Indie", "32"),
        Map.entry("Arcade", "33"), Map.entry("Visual Novel", "34"),
        Map.entry("Card & Board Game", "35"), Map.entry("MOBA", "36")
    );

    private static final Map<String, String> THEME_MAP = new HashMap<>();
    static {
        THEME_MAP.put("Fantasy", "17");
        THEME_MAP.put("Science fiction", "18");
        THEME_MAP.put("Horror", "19");
        THEME_MAP.put("Survival", "21");
        THEME_MAP.put("Historical", "22");
        THEME_MAP.put("Stealth", "27");
        THEME_MAP.put("Comedy", "20");
        THEME_MAP.put("Business", "23");
        THEME_MAP.put("Drama", "31");
        THEME_MAP.put("Non-fiction", "32");
        THEME_MAP.put("Sandbox", "33");
        THEME_MAP.put("Educational", "34");
        THEME_MAP.put("Kids", "35");
        THEME_MAP.put("Open world", "38");
        THEME_MAP.put("Warfare", "39");
        THEME_MAP.put("Party", "40");
        THEME_MAP.put("4X (explore, expand, exploit, and exterminate)", "41");
        THEME_MAP.put("Mystery", "43");
        THEME_MAP.put("Erotic", "42");
    }

    private static final String FIELDS = "fields name, platforms.name, first_release_date, cover.url, genres.name, themes.name; ";

    private final WebClient webClient;
    private final IgdbAuthService igdbAuthService;
    private final ObjectMapper objectMapper;

    public IgdbClient(IgdbAuthService igdbAuthService) {
        this.webClient = IgdbAuthService.webClientBuilder()
                .baseUrl(IGDB_BASE_URL)
                .build();
        this.igdbAuthService = igdbAuthService;
        this.objectMapper = new ObjectMapper();
    }

    public List<GameResult> searchMultipleGames(String gameName) {
        if (!igdbAuthService.isConfigured()) {
            log.warn("IGDB not configured, cannot search");
            return Collections.emptyList();
        }

        var cleanName = FormatUtil.removeAccents(gameName);
        var query = "fields name, platforms.name, first_release_date, cover.url, genres.name, themes.name; "
                  + "search \"" + cleanName + "\"; limit 20;";

        return executeIgdbQuery(query);
    }

    public List<List<GameResult>> searchRecommendations(RecommendationCriteria criteria,
                                                         List<WeightedEntry> rankedGenres,
                                                         List<WeightedEntry> rankedThemes) {
        if (!igdbAuthService.isConfigured()) {
            log.warn("IGDB not configured, cannot search recommendations");
            return List.of(List.of(), List.of());
        }

        var topGenreIds = rankedGenres.stream()
            .map(w -> GENRE_MAP.get(w.name()))
            .filter(id -> id != null).toList();
        var topThemeIds = rankedThemes.stream()
            .map(w -> THEME_MAP.get(w.name()))
            .filter(id -> id != null).toList();

        var prefFilter = buildPrefFilter(topGenreIds, topThemeIds);
        var minDateFilter = buildMinDateFilter(criteria.minYear());
        var maxDateFilter = buildMaxDateFilter(criteria.maxYear());

        var prefQuery = FIELDS
            + "where total_rating >= 70 & total_rating_count > 25"
            + prefFilter + minDateFilter + maxDateFilter
            + "; limit 500; sort total_rating desc;";

        var trendingQuery = FIELDS
            + "where first_release_date > 1640995200 & total_rating_count > 10"
            + minDateFilter + maxDateFilter
            + "; limit 100; sort total_rating_count desc;";

        var prefResults = executeIgdbQuery(prefQuery);
        var trendingResults = executeIgdbQuery(trendingQuery);

        return List.of(prefResults, trendingResults);
    }

    public List<GameResult> searchMultipleGamesForMigration(String gameName) {
        return searchMultipleGames(gameName);
    }

    private String buildPrefFilter(List<String> genreIds, List<String> themeIds) {
        boolean hasGenres = !genreIds.isEmpty();
        boolean hasThemes = !themeIds.isEmpty();

        if (hasGenres && hasThemes) {
            return " & (genres = (" + String.join(",", genreIds) + ") | themes = (" + String.join(",", themeIds) + "))";
        } else if (hasGenres) {
            return " & genres = (" + String.join(",", genreIds) + ")";
        } else if (hasThemes) {
            return " & themes = (" + String.join(",", themeIds) + ")";
        }
        return "";
    }

    private String buildMinDateFilter(Integer minYear) {
        if (minYear != null) {
            return " & first_release_date >= " + mkTimestamp(minYear);
        }
        return " & first_release_date >= 1104537600";
    }

    private String buildMaxDateFilter(Integer maxYear) {
        if (maxYear != null) {
            return " & first_release_date <= " + (mkTimestamp(maxYear) + 31535999);
        }
        return "";
    }

    private int mkTimestamp(int year) {
        return (year - 1970) * 31536000 + 86400;
    }

    private List<GameResult> executeIgdbQuery(String query) {
        try {
            var root = executeIgdbRawQuery(query);
            if (root == null || !root.isArray()) return Collections.emptyList();

            var results = new ArrayList<GameResult>();
            for (JsonNode gameNode : root) {
                var result = parseGameResult(gameNode);
                if (result != null) results.add(result);
            }
            return results;
        } catch (Exception e) {
            log.error("IGDB query error: {} | query: {}", e.getMessage(), query.length() > 150 ? query.substring(0, 150) : query, e);
            return Collections.emptyList();
        }
    }

    private JsonNode executeIgdbRawQuery(String query) {
        try {
            var clientId = igdbAuthService.getClientId();
            var token = igdbAuthService.getBearerToken();

            if (token == null) {
                log.error("IGDB token is null");
                return null;
            }

            log.debug("IGDB query: {}", query);

            var response = webClient.post()
                .header("Client-ID", clientId)
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "text/plain")
                .bodyValue(query)
                .retrieve()
                .bodyToMono(String.class)
                .onErrorResume(e -> {
                    log.error("IGDB HTTP error for query [{}]: {} | type: {}", query.length() > 80 ? query.substring(0, 80) : query, e.getMessage(), e.getClass().getSimpleName(), e);
                    return Mono.just("");
                })
                .block(Duration.ofSeconds(30));

            if (response == null || response.isEmpty()) {
                log.warn("IGDB empty response for query: {}", query.length() > 100 ? query.substring(0, 100) : query);
                return null;
            }

            var root = objectMapper.readTree(response);
            if (!root.isArray()) {
                log.warn("IGDB non-array response ({} chars): {}", response.length(), response.length() > 500 ? response.substring(0, 500) : response);
                return null;
            }

            log.debug("IGDB returned {} results", root.size());
            return root;
        } catch (Exception e) {
            log.error("IGDB raw query error: {} | query: {}", e.getMessage(), query.length() > 150 ? query.substring(0, 150) : query, e);
            return null;
        }
    }

    private GameResult parseGameResult(JsonNode node) {
        try {
            var name = node.get("name").asText();

            var platforms = new ArrayList<String>();
            if (node.has("platforms")) {
                for (var p : node.get("platforms")) {
                    if (p.has("name")) platforms.add(p.get("name").asText());
                }
            }

            Integer year = null;
            if (node.has("first_release_date") && !node.get("first_release_date").isNull()) {
                year = FormatUtil.timestampToYear(node.get("first_release_date").asLong());
            }

            String coverUrl = null;
            if (node.has("cover") && !node.get("cover").isNull()) {
                var cover = node.get("cover");
                if (cover.has("url")) {
                    var url = cover.get("url").asText();
                    url = url.replace("t_thumb", "t_720p");
                    coverUrl = "https:" + url;
                }
            }

            var genres = new ArrayList<String>();
            if (node.has("genres")) {
                for (var g : node.get("genres")) {
                    if (g.has("name")) genres.add(g.get("name").asText());
                }
            }

            var themes = new ArrayList<String>();
            if (node.has("themes")) {
                for (var t : node.get("themes")) {
                    if (t.has("name")) themes.add(t.get("name").asText());
                }
            }

            return new GameResult(name, platforms, year, coverUrl, genres, themes);
        } catch (Exception e) {
            return null;
        }
    }
}
