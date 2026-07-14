package com.gamesbacklog.model;

public record Game(int id, int userId, String title, String coverUrl, double score,
                   String platform, boolean played, boolean platinumed,
                   String genres, String themes) {}
