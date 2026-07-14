package com.gamesbacklog.service;

import com.gamesbacklog.client.IgdbClient;
import com.gamesbacklog.model.GameResult;
import com.gamesbacklog.repository.GameRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class GameService {

    private final GameRepository gameRepository;
    private final IgdbClient igdbClient;

    public GameService(GameRepository gameRepository, IgdbClient igdbClient) {
        this.gameRepository = gameRepository;
        this.igdbClient = igdbClient;
    }

    public List<GameResult> searchGames(String name) {
        return igdbClient.searchMultipleGames(name);
    }

    public int saveGame(int userId, String title, double score, String platform,
                        String coverUrl, boolean played, boolean platinumed) {
        var gameResults = igdbClient.searchMultipleGames(title);
        var genres = findGenresThemes(gameResults, title).genres();
        var themes = findGenresThemes(gameResults, title).themes();
        return gameRepository.insert(userId, title, score, platform, coverUrl, played, platinumed, genres, themes);
    }

    public Optional<GameResult> findExactMatch(List<GameResult> results, String name) {
        return results.stream()
                .filter(g -> g.name().equalsIgnoreCase(name))
                .findFirst()
                .or(() -> results.isEmpty() ? Optional.empty() : Optional.of(results.getFirst()));
    }

    private GenresThemes findGenresThemes(List<GameResult> results, String title) {
        var match = findExactMatch(results, title);
        if (match.isPresent()) {
            var r = match.get();
            return new GenresThemes(
                    String.join(",", r.genres()),
                    String.join(",", r.themes())
            );
        }
        return new GenresThemes(null, null);
    }

    private record GenresThemes(String genres, String themes) {}
}
