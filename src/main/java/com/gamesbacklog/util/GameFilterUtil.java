package com.gamesbacklog.util;

import com.gamesbacklog.model.Game;

import java.util.Comparator;
import java.util.List;

public class GameFilterUtil {

    public static List<Game> filterGames(List<Game> games, String platform, String search,
                                          Boolean wantToPlay, Boolean played, Boolean platinumed) {
        var result = games;

        if (platform != null && !platform.isEmpty()) {
            result = result.stream()
                .filter(g -> platform.equals(g.platform()))
                .toList();
        }

        if (search != null && !search.isEmpty()) {
            var lower = search.toLowerCase();
            result = result.stream()
                .filter(g -> g.title().toLowerCase().contains(lower))
                .toList();
        }

        if (Boolean.TRUE.equals(wantToPlay)) {
            result = result.stream()
                .filter(g -> !g.played())
                .toList();
        }

        if (Boolean.TRUE.equals(played)) {
            result = result.stream()
                .filter(Game::played)
                .toList();
        }

        if (Boolean.TRUE.equals(platinumed)) {
            result = result.stream()
                .filter(Game::platinumed)
                .toList();
        }

        return result;
    }

    public static List<Game> sortGames(List<Game> games, String sortBy) {
        if ("score".equals(sortBy)) {
            return games.stream()
                .sorted(Comparator.comparingDouble(Game::score).reversed())
                .toList();
        }
        if ("alpha".equals(sortBy)) {
            return games.stream()
                .sorted(Comparator.comparing(g -> g.title().toLowerCase()))
                .toList();
        }
        return games.stream()
            .sorted(Comparator.comparingInt(Game::id).reversed())
            .toList();
    }
}
