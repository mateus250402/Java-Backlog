package com.gamesbacklog.service;

import com.gamesbacklog.client.IgdbClient;
import com.gamesbacklog.model.Game;
import com.gamesbacklog.model.GameResult;
import com.gamesbacklog.model.RecommendationCriteria;
import com.gamesbacklog.model.RecommendationCriteria.StatEntry;
import com.gamesbacklog.repository.GameRepository;
import com.gamesbacklog.repository.IgnoredRecommendationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;

@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);

    private final GameRepository gameRepository;
    private final IgnoredRecommendationRepository ignoredRecommendationRepository;
    private final IgdbClient igdbClient;

    public RecommendationService(GameRepository gameRepository,
                                  IgnoredRecommendationRepository ignoredRecommendationRepository,
                                  IgdbClient igdbClient) {
        this.gameRepository = gameRepository;
        this.ignoredRecommendationRepository = ignoredRecommendationRepository;
        this.igdbClient = igdbClient;
    }

    public record RecommendationResult(
        List<GameResult> trending,
        List<GameResult> recommended
    ) {}

    public record WeightedEntry(String name, double weight) {}

    public RecommendationResult getRecommendations(int userId, Integer minYear, Integer maxYear) {
        var allGames = gameRepository.findAllByUserId(userId);

        var processedGames = allGames.stream()
            .map(g -> g.played() ? g : new Game(g.id(), g.userId(), g.title(), g.coverUrl(), 7.5,
                g.platform(), g.played(), g.platinumed(), g.genres(), g.themes()))
            .toList();

        var genreStats = processStats(Game::genres, processedGames);
        var themeStats = processStats(Game::themes, processedGames);

        var criteria = new RecommendationCriteria(genreStats, themeStats, minYear, maxYear);

        var rankedGenres = rankByPreference(genreStats).stream().limit(5).toList();
        var rankedThemes = rankByPreference(themeStats).stream().limit(5).toList();

        var rawResults = igdbClient.searchRecommendations(criteria, rankedGenres, rankedThemes);
        var rawPref = rawResults.get(0);
        var rawTrending = rawResults.get(1);

        log.debug("IGDB raw results - pref: {}, trending: {}", rawPref.size(), rawTrending.size());
        log.debug("Ranked genres: {}", rankedGenres.stream().map(WeightedEntry::name).toList());
        log.debug("Ranked themes: {}", rankedThemes.stream().map(WeightedEntry::name).toList());

        var ignoredTitles = ignoredRecommendationRepository.findTitlesByUserId(userId);
        var excludeTitles = new ArrayList<String>();
        allGames.forEach(g -> excludeTitles.add(g.title()));
        excludeTitles.addAll(ignoredTitles);

        java.util.function.Predicate<GameResult> isVisibleGame = g -> isNewGame(excludeTitles, g) && !isAndroidOnly(g);

        var filteredPref = rawPref.stream().filter(isVisibleGame).toList();
        var filteredTrending = rawTrending.stream().filter(isVisibleGame).toList();

        log.debug("Filtered results - pref: {}, trending: {}", filteredPref.size(), filteredTrending.size());

        var scored = filteredPref.stream()
            .map(g -> new Object[]{calculateMatchScore(g, rankedGenres, rankedThemes), g})
            .sorted((a, b) -> Double.compare((double) b[0], (double) a[0]))
            .toList();

        var top30Match = scored.stream().limit(30).map(a -> (GameResult) a[1]).toList();
        var shuffledMatch = shuffleList(top30Match);
        var recommendedFinal = shuffledMatch.stream().limit(21).toList();

        var shuffledTrending = shuffleList(filteredTrending);
        var trendingFinal = shuffledTrending.stream().limit(18).toList();

        return new RecommendationResult(trendingFinal, recommendedFinal);
    }

    public List<StatEntry> processStats(Function<Game, String> fieldAccessor, List<Game> games) {
        var statMap = new LinkedHashMap<String, double[]>();

        for (var game : games) {
            var field = fieldAccessor.apply(game);
            if (field == null || field.isBlank()) continue;

            var items = field.split(",");
            for (var item : items) {
                var trimmed = item.trim();
                if (trimmed.isEmpty()) continue;

                statMap.merge(trimmed, new double[]{1, game.score()}, (existing, incoming) -> {
                    existing[0] += incoming[0];
                    existing[1] += incoming[1];
                    return existing;
                });
            }
        }

        return statMap.entrySet().stream()
            .map(e -> new StatEntry(e.getKey(), (int) e.getValue()[0], e.getValue()[1]))
            .sorted(Comparator.comparingInt(StatEntry::count).reversed())
            .toList();
    }

    public List<WeightedEntry> rankByPreference(List<StatEntry> stats) {
        return stats.stream()
            .map(s -> {
                double avg = s.count() > 0 ? s.scoreSum() / s.count() : 0;
                double volumeScore = Math.log(s.count() + 1) / Math.log(2) * 3.0;
                double baseWeight = volumeScore + (avg * 1.2);
                double weight = "action".equalsIgnoreCase(s.name().trim()) ? 0.0 : baseWeight;
                return new WeightedEntry(s.name(), weight);
            })
            .sorted(Comparator.comparingDouble(WeightedEntry::weight).reversed())
            .toList();
    }

    public double calculateMatchScore(GameResult game, List<WeightedEntry> genreWeights, List<WeightedEntry> themeWeights) {
        double gScore = game.genres().stream()
            .mapToDouble(g -> genreWeights.stream()
                .filter(w -> w.name().equalsIgnoreCase(g.trim()))
                .mapToDouble(WeightedEntry::weight)
                .sum())
            .sum();

        double tScore = game.themes().stream()
            .mapToDouble(t -> themeWeights.stream()
                .filter(w -> w.name().equalsIgnoreCase(t.trim()))
                .mapToDouble(WeightedEntry::weight)
                .sum())
            .sum();

        return gScore + tScore;
    }

    public boolean isNewGame(List<String> excludeTitles, GameResult candidate) {
        var recName = candidate.name().toLowerCase();
        var blacklist = List.of(" dlc", " bundle", " expansion", " season pass",
            " soundtrack", " artbook", " skin pack", " pass ", " pack");
        var isSecondaryContent = blacklist.stream().anyMatch(recName::contains);
        if (isSecondaryContent) return false;

        var recBase = cleanName(recName);
        for (var owned : excludeTitles) {
            var ownedLower = owned.toLowerCase();
            var ownedBase = cleanName(ownedLower);
            if (recName.equals(ownedLower)) return false;
            if (recBase.length() > 5 && recBase.equals(ownedBase)) return false;
            if (ownedBase.length() > 5 && ownedBase.contains(recBase)) return false;
            if (recBase.length() > 5 && recBase.contains(ownedBase)) return false;
        }
        return true;
    }

    private String cleanName(String name) {
        return name
            .replace(": wild hunt", "").replace("wild hunt", "")
            .replace(" edition", "").replace(" definitive", "")
            .replace(" remastered", "").replace(" remaster", "")
            .replace(" anthology", "").replace(" special", "")
            .replace(" deluxe", "").replace(" gold", "")
            .replace(" complete", "").replace(" game of the year", "")
            .replace(" - ", " ").replace(":", "")
            .replace(" goty", "")
            .strip();
    }

    public boolean isAndroidOnly(GameResult game) {
        var platforms = game.platforms().stream().map(String::toLowerCase).toList();
        return !platforms.isEmpty() && platforms.stream().allMatch("android"::equals);
    }

    public <T> List<T> shuffleList(List<T> list) {
        var indexed = new ArrayList<int[]>();
        var rng = new Random();
        for (int i = 0; i < list.size(); i++) {
            indexed.add(new int[]{rng.nextInt(100001), i});
        }
        indexed.sort(Comparator.comparingInt(a -> a[0]));
        return indexed.stream().map(a -> list.get(a[1])).toList();
    }
}
