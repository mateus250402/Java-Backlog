package com.gamesbacklog.repository;

import com.gamesbacklog.model.Game;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Statement;
import java.sql.Types;
import java.util.List;
import java.util.Optional;

@Repository
public class GameRepository {

    private final JdbcTemplate jdbc;

    public GameRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private final org.springframework.jdbc.core.RowMapper<Game> ROW_MAPPER = (rs, rowNum) -> new Game(
        rs.getInt("id"),
        rs.getInt("user_id"),
        rs.getString("title"),
        rs.getString("cover_url"),
        rs.getDouble("score"),
        rs.getString("platform"),
        rs.getInt("jogado") == 1,
        rs.getInt("platinado") == 1,
        rs.getString("genres"),
        rs.getString("themes")
    );

    public List<Game> findAllByUserId(int userId) {
        String sql = "SELECT id, user_id, title, score, platform, cover_url, jogado, platinado, genres, themes "
                   + "FROM games WHERE user_id = ? ORDER BY id ASC";
        return jdbc.query(sql, ROW_MAPPER, userId);
    }

    public Optional<Game> findById(int id) {
        String sql = "SELECT id, user_id, title, score, platform, cover_url, jogado, platinado, genres, themes "
                   + "FROM games WHERE id = ?";
        var rows = jdbc.query(sql, ROW_MAPPER, id);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.getFirst());
    }

    public int insert(int userId, String title, double score, String platform,
                      String coverUrl, boolean played, boolean platinumed,
                      String genres, String themes) {
        var keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                "INSERT INTO games (user_id, title, score, platform, cover_url, jogado, platinado, genres, themes) "
              + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS
            );
            ps.setInt(1, userId);
            ps.setString(2, title);
            ps.setDouble(3, score);
            ps.setString(4, platform);
            if (coverUrl != null && !coverUrl.isEmpty()) {
                ps.setString(5, coverUrl);
            } else {
                ps.setNull(5, Types.VARCHAR);
            }
            ps.setInt(6, played ? 1 : 0);
            ps.setInt(7, platinumed ? 1 : 0);
            if (genres != null) {
                ps.setString(8, genres);
            } else {
                ps.setNull(8, Types.VARCHAR);
            }
            if (themes != null) {
                ps.setString(9, themes);
            } else {
                ps.setNull(9, Types.VARCHAR);
            }
            return ps;
        }, keyHolder);
        return keyHolder.getKey().intValue();
    }

    public void update(int id, String title, double score, String platform,
                       String coverUrl, boolean played, boolean platinumed,
                       String genres, String themes) {
        jdbc.update(
            "UPDATE games SET title = ?, score = ?, platform = ?, cover_url = ?, "
          + "jogado = ?, platinado = ?, genres = ?, themes = ? WHERE id = ?",
            title, score, platform,
            coverUrl != null && !coverUrl.isEmpty() ? coverUrl : null,
            played ? 1 : 0, platinumed ? 1 : 0,
            genres, themes, id
        );
    }

    public void deleteById(int id) {
        jdbc.update("DELETE FROM games WHERE id = ?", id);
    }
}
