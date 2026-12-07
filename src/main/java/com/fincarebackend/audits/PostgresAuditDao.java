package com.fincarebackend.audits;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;

@Repository
public class PostgresAuditDao implements AuditDao {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Audit> rowMapper = (rs, rowNum) -> Audit.fromResultSet(rs, "");

    public PostgresAuditDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Audit createAudit(Audit audit) throws BadRequestException {
        if (audit == null) {
            throw new BadRequestException("Audit cannot be null");
        }

        var sqlQuery = """
                INSERT INTO audit_logs
                (user_id, action, entity_type, entity_id, description)
                VALUES
                (?, ?, ?, ?, ?)
                RETURNING *
                """;

        return this.jdbcTemplate.queryForObject(
                sqlQuery,
                rowMapper,
                audit.userId(),
                audit.action(),
                audit.entityType(),
                audit.entityId(),
                audit.description()
        );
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
