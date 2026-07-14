package com.gamesbacklog.model;

import java.util.List;

public record GameResult(String name, List<String> platforms, Integer year,
                          String coverUrl, List<String> genres, List<String> themes) {}
