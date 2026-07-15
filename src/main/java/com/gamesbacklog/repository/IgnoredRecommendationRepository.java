package com.gamesbacklog.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class IgnoredRecommendationRepository {

    private final JdbcTemplate jdbc;

    public IgnoredRecommendationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(int userId, String title) {
        jdbc.update("INSERT INTO ignored_recommendations (user_id, title) VALUES (?, ?)", userId, title);
    }

    public List<String> findTitlesByUserId(int userId) {
        return jdbc.queryForList(
            "SELECT title FROM ignored_recommendations WHERE user_id = ?",
            String.class, userId
        );
    }
}
