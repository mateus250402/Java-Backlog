package com.gamesbacklog.model;

import java.util.List;

public record RecommendationCriteria(
    List<StatEntry> genreStats,
    List<StatEntry> themeStats,
    Integer minYear,
    Integer maxYear
) {
    public record StatEntry(String name, int count, double scoreSum) {}
}
