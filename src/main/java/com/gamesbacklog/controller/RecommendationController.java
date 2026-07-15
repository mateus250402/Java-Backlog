package com.gamesbacklog.controller;

import com.gamesbacklog.client.IgdbClient;
import com.gamesbacklog.repository.GameRepository;
import com.gamesbacklog.repository.IgnoredRecommendationRepository;
import com.gamesbacklog.service.RecommendationService;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class RecommendationController {

    private static final Logger log = LoggerFactory.getLogger(RecommendationController.class);

    private final RecommendationService recommendationService;
    private final IgnoredRecommendationRepository ignoredRecommendationRepository;
    private final GameRepository gameRepository;
    private final IgdbClient igdbClient;

    public RecommendationController(RecommendationService recommendationService,
                                     IgnoredRecommendationRepository ignoredRecommendationRepository,
                                     GameRepository gameRepository,
                                     IgdbClient igdbClient) {
        this.recommendationService = recommendationService;
        this.ignoredRecommendationRepository = ignoredRecommendationRepository;
        this.gameRepository = gameRepository;
        this.igdbClient = igdbClient;
    }

    private Integer getUserId(HttpSession session) {
        return (Integer) session.getAttribute("userId");
    }

    @GetMapping("/recomend")
    public String getRecomend(@RequestParam(value = "min_year", required = false) Integer minYear,
                               @RequestParam(value = "max_year", required = false) Integer maxYear,
                               HttpSession session, Model model) {
        var userId = getUserId(session);
        if (userId == null) return "redirect:/login";

        var result = recommendationService.getRecommendations(userId, minYear, maxYear);

        model.addAttribute("trendingGames", result.trending());
        model.addAttribute("recommendedGames", result.recommended());
        model.addAttribute("minYear", minYear);
        model.addAttribute("maxYear", maxYear);
        model.addAttribute("activePage", "recomend");
        return "recommendation";
    }

    @PostMapping("/recomend")
    public String postRecomend() {
        return "redirect:/recomend";
    }

    @PostMapping("/ignore-recomend")
    public String postIgnoreRecomend(@RequestParam("title") String title,
                                      HttpSession session) {
        var userId = getUserId(session);
        if (userId == null) return "redirect:/login";

        ignoredRecommendationRepository.insert(userId, title);
        return "redirect:/recomend";
    }

    @GetMapping("/migrate-metadata")
    public String getMigrateMetadata(HttpSession session) {
        var userId = getUserId(session);
        if (userId == null) return "redirect:/login";

        var allGames = gameRepository.findAllByUserId(userId);
        var gamesToUpdate = allGames.stream()
            .filter(g -> g.genres() == null || g.themes() == null)
            .toList();

        log.info("Iniciando migração para {} jogos do usuário {}", gamesToUpdate.size(), userId);

        for (var game : gamesToUpdate) {
            log.info("Migrando: {}", game.title());
            var results = igdbClient.searchMultipleGamesForMigration(game.title());
            var match = results.stream()
                .filter(r -> r.name().equalsIgnoreCase(game.title()))
                .findFirst()
                .or(() -> results.isEmpty() ? java.util.Optional.empty() : java.util.Optional.of(results.getFirst()));

            match.ifPresent(r -> {
                var genres = String.join(",", r.genres());
                var themes = String.join(",", r.themes());
                gameRepository.update(game.id(), game.title(), game.score(), game.platform(),
                    game.coverUrl(), game.played(), game.platinumed(),
                    genres.isEmpty() ? null : genres, themes.isEmpty() ? null : themes);
                log.info("Sucesso: {}", game.title());
            });

            if (match.isEmpty()) {
                log.info("Não encontrado na API: {}", game.title());
            }
        }

        return "redirect:/recomend";
    }
}
