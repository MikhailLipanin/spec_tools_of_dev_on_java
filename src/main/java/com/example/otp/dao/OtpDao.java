package com.example.otp.dao;

import com.example.otp.model.OtpCode;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Repository
public class OtpDao {

    private final NamedParameterJdbcTemplate jdbc;

    public OtpDao(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void save(OtpCode otp) {
        String sql = """
                INSERT INTO otp_codes (user_id, operation_id, code, status, created_at, expires_at)
                VALUES (:userId, :operationId, :code, :status, :createdAt, :expiresAt)
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("userId", otp.getUserId())
                .addValue("operationId", otp.getOperationId())
                .addValue("code", otp.getCode())
                .addValue("status", otp.getStatus())
                .addValue("createdAt", Timestamp.from(otp.getCreatedAt().toInstant()))
                .addValue("expiresAt", Timestamp.from(otp.getExpiresAt().toInstant())));
    }

    public Optional<OtpCode> findActiveByOperationIdAndCode(String operationId, String code) {
        String sql = """
                SELECT id, user_id, operation_id, code, status, created_at, expires_at
                FROM otp_codes
                WHERE operation_id = :operationId
                  AND code = :code
                  AND status = 'ACTIVE'
                  AND expires_at > NOW()
                """;
        List<OtpCode> results = jdbc.query(sql,
                new MapSqlParameterSource()
                        .addValue("operationId", operationId)
                        .addValue("code", code),
                (rs, rowNum) -> mapRow(rs));
        return results.stream().findFirst();
    }

    public void markAsUsed(Long id) {
        jdbc.update("UPDATE otp_codes SET status = 'USED' WHERE id = :id",
                new MapSqlParameterSource("id", id));
    }

    public int expireOldCodes() {
        return jdbc.update(
                "UPDATE otp_codes SET status = 'EXPIRED' WHERE status = 'ACTIVE' AND expires_at < NOW()",
                new MapSqlParameterSource());
    }

    private OtpCode mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        OtpCode otp = new OtpCode();
        otp.setId(rs.getLong("id"));
        otp.setUserId(rs.getLong("user_id"));
        otp.setOperationId(rs.getString("operation_id"));
        otp.setCode(rs.getString("code"));
        otp.setStatus(rs.getString("status"));
        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            otp.setCreatedAt(createdAt.toInstant().atOffset(ZoneOffset.UTC));
        }
        Timestamp expiresAt = rs.getTimestamp("expires_at");
        if (expiresAt != null) {
            otp.setExpiresAt(expiresAt.toInstant().atOffset(ZoneOffset.UTC));
        }
        return otp;
    }
}
