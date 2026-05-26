package com.example.otp.dao;

import com.example.otp.model.User;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class UserDao {

    private final NamedParameterJdbcTemplate jdbc;

    public UserDao(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<User> findByLogin(String login) {
        String sql = "SELECT id, login, password, role FROM users WHERE login = :login";
        List<User> results = jdbc.query(sql,
                new MapSqlParameterSource("login", login),
                (rs, rowNum) -> {
                    User u = new User();
                    u.setId(rs.getLong("id"));
                    u.setLogin(rs.getString("login"));
                    u.setPassword(rs.getString("password"));
                    u.setRole(rs.getString("role"));
                    return u;
                });
        return results.stream().findFirst();
    }

    public void save(User user) {
        String sql = "INSERT INTO users (login, password, role) VALUES (:login, :password, :role)";
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("login", user.getLogin())
                .addValue("password", user.getPassword())
                .addValue("role", user.getRole()));
    }

    public List<User> findAllNonAdmins() {
        String sql = "SELECT id, login, password, role FROM users WHERE role != 'ADMIN'";
        return jdbc.query(sql, (rs, rowNum) -> {
            User u = new User();
            u.setId(rs.getLong("id"));
            u.setLogin(rs.getString("login"));
            u.setPassword(rs.getString("password"));
            u.setRole(rs.getString("role"));
            return u;
        });
    }

    public void deleteById(Long id) {
        jdbc.update("DELETE FROM users WHERE id = :id",
                new MapSqlParameterSource("id", id));
    }

    public boolean existsAdmin() {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE role = 'ADMIN'",
                new MapSqlParameterSource(),
                Integer.class);
        return count != null && count > 0;
    }

    public Optional<User> findById(Long id) {
        String sql = "SELECT id, login, password, role FROM users WHERE id = :id";
        List<User> results = jdbc.query(sql,
                new MapSqlParameterSource("id", id),
                (rs, rowNum) -> {
                    User u = new User();
                    u.setId(rs.getLong("id"));
                    u.setLogin(rs.getString("login"));
                    u.setPassword(rs.getString("password"));
                    u.setRole(rs.getString("role"));
                    return u;
                });
        return results.stream().findFirst();
    }
}
