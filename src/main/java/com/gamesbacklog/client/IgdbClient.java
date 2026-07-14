package com.gamesbacklog.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gamesbacklog.model.GameResult;
import com.gamesbacklog.service.IgdbAuthService;
import com.gamesbacklog.util.FormatUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Component
public class IgdbClient {

    private static final Logger log = LoggerFactory.getLogger(IgdbClient.class);
    private static final String IGDB_BASE_URL = "https://api.igdb.com/v4/games";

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

        try {
            var clientId = igdbAuthService.getClientId();
            var token = igdbAuthService.getBearerToken();

            if (token == null) {
                log.error("IGDB token is null");
                return Collections.emptyList();
            }

            var response = webClient.post()
                    .header("Client-ID", clientId)
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "text/plain")
                    .bodyValue(query)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block(Duration.ofSeconds(30));

            if (response == null) return Collections.emptyList();

            var jsonArray = objectMapper.readTree(response);
            var results = new ArrayList<GameResult>();

            for (JsonNode gameNode : jsonArray) {
                var result = parseGameResult(gameNode);
                if (result != null) {
                    results.add(result);
                }
            }
            return results;
        } catch (Exception e) {
            log.error("IGDB search error: {}", e.getMessage());
            return Collections.emptyList();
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
