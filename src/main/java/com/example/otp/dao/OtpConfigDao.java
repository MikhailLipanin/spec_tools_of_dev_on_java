package com.example.otp.dao;

import com.example.otp.model.OtpConfig;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class OtpConfigDao {

    private final NamedParameterJdbcTemplate jdbc;

    public OtpConfigDao(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public OtpConfig get() {
        return jdbc.queryForObject(
                "SELECT id, code_length, ttl_seconds FROM otp_config WHERE id = 1",
                new MapSqlParameterSource(),
                (rs, rowNum) -> new OtpConfig(
                        rs.getLong("id"),
                        rs.getInt("code_length"),
                        rs.getInt("ttl_seconds")));
    }

    public void update(int codeLength, int ttlSeconds) {
        jdbc.update(
                "UPDATE otp_config SET code_length = :codeLength, ttl_seconds = :ttlSeconds WHERE id = 1",
                new MapSqlParameterSource()
                        .addValue("codeLength", codeLength)
                        .addValue("ttlSeconds", ttlSeconds));
    }
}
