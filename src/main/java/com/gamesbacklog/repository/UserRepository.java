package com.gamesbacklog.repository;

import com.gamesbacklog.model.User;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Statement;
import java.util.Optional;

@Repository
public class UserRepository {

    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int insert(String email, String passwordHash) {
        var keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                "INSERT INTO users (email, password_hash) VALUES (?, ?)",
                Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, email);
            ps.setString(2, passwordHash);
            return ps;
        }, keyHolder);
        return keyHolder.getKey().intValue();
    }

    public int updatePassword(String email, String newPasswordHash) {
        return jdbc.update("UPDATE users SET password_hash = ? WHERE email = ?", newPasswordHash, email);
    }

    public Optional<User> findByEmail(String email) {
        var rows = jdbc.query(
            "SELECT id, email, password_hash FROM users WHERE email = ?",
            (rs, rowNum) -> new User(rs.getInt("id"), rs.getString("email"), rs.getString("password_hash")),
            email
        );
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.getFirst());
    }
}
