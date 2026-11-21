package com.fincarebackend.audits;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.sql.Statement;
import java.util.Collections;
import java.util.List;

public class PostgresAuditDao implements AuditDao {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Audit> rowMapper = (rs, rowNum) -> Audit.fromResultSet(rs, "");

    public PostgresAuditDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Audit createAudit(Audit audit) throws BadRequestException, NotFoundException {
        if (audit == null) {
            throw new BadRequestException("Audit cannot be null");
        }

        var sqlQuery = """
                INSERT INTO audit_logs
                (user_id, action, entity_type, entity_id, description)
                VALUES
                (?, ?, ?, ?, ?)
                """;

        var key = new GeneratedKeyHolder();

        this.jdbcTemplate.update(conn -> {
            var prepStatement = conn.prepareStatement(sqlQuery, Statement.RETURN_GENERATED_KEYS);
            prepStatement.setObject(1, audit.userId());
            prepStatement.setString(2, audit.action());
            prepStatement.setString(3, audit.entityType());
            prepStatement.setLong(4, audit.entityId());
            prepStatement.setString(5, audit.description());
            return prepStatement;
        }, key);

        Number id = (Number) key.getKeys().get("id");
        Long auditId = id.longValue();
        return this.findById(auditId);
    }

    @Override
    public Audit findById(Long id) throws NotFoundException {
        try {
            return jdbcTemplate.queryForObject("SELECT * FROM audit_logs WHERE id = ?", rowMapper, id);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Audit with id " + id + " not found");
        }
    }

    @Override
    public List<Audit> findAll(int limit, int offset) throws BadRequestException {
        if (limit < 0 || offset < 0)
            throw new BadRequestException("Limit and offset must be positive");

        var sqlQuery = """
                SELECT * 
                FROM audit_logs 
                ORDER BY created_at DESC, id DESC
                LIMIT ? OFFSET ?
                """;

        return Collections.unmodifiableList(jdbcTemplate.query(sqlQuery, rowMapper, limit, offset));
    }

    @Override
    public List<Audit> findByUserId(Long userId, int limit, int offset) throws BadRequestException {
        if (limit < 0 || offset < 0)
            throw new BadRequestException("Limit and offset must be positive");

        var sqlQuery = """
                SELECT * 
                FROM audit_logs 
                WHERE user_id = ? 
                ORDER BY created_at DESC, id DESC
                LIMIT ? OFFSET ?
                """;

        return Collections.unmodifiableList(jdbcTemplate.query(sqlQuery, rowMapper, userId, limit, offset));
    }
}
