package com.gamesbacklog.dto;

public record GameForm(String name, String coverUrl, String originalName, String source,
                        String score, String platform, String played, String platinumed) {}
