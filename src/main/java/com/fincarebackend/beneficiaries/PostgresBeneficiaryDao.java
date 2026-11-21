package com.fincarebackend.beneficiaries;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.sql.Statement;
import java.util.Collections;
import java.util.List;

public class PostgresBeneficiaryDao implements BeneficiaryDao {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Beneficiary> rowMapper = (rs, rowNum) -> Beneficiary.fromResultSet(rs, "");

    public PostgresBeneficiaryDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Beneficiary createBeneficiary(Beneficiary beneficiary) throws BadRequestException, NotFoundException {
        if (beneficiary == null)
            throw new BadRequestException("Beneficiary cannot be null");

        if (isBeneficiaryAlreadyExists(beneficiary.userId(), beneficiary.recipientId()))
            throw new BadRequestException("Beneficiary already exists");

        var sqlQuerry = """
                INSERT INTO beneficiaries
                (user_id, recipient_account_id, nickname)
                VALUES (?, ?, ?)
                """;

        var key = new GeneratedKeyHolder();

        this.jdbcTemplate.update(conn -> {
            var prepStatement = conn.prepareStatement(sqlQuerry, Statement.RETURN_GENERATED_KEYS);
            prepStatement.setLong(1, beneficiary.userId());
            prepStatement.setLong(2, beneficiary.recipientId());
            prepStatement.setString(3, beneficiary.nickname());
            return prepStatement;
        }, key);

        Number id = (Number) key.getKeys().get("id");
        Long beneficiaryId = id.longValue();
        return this.findById(beneficiaryId);
    }

    private boolean isBeneficiaryAlreadyExists(Long userId, Long recipientId) {
        var sqlQuery = """
                SELECT COUNT(*)
                FROM beneficiaries
                WHERE user_id = ? AND recipient_account_id = ?
                """;

        Integer count = this.jdbcTemplate.queryForObject(sqlQuery, Integer.class, userId, recipientId);

        return count != null && count > 0;
    }

    @Override
    public Beneficiary updateBeneficiaryNickname(Beneficiary beneficiary) throws BadRequestException, NotFoundException {
        if (beneficiary == null)
            throw new BadRequestException("Beneficiary cannot be null");

        if (beneficiary.id() == null || beneficiary.id().equals(0L))
            throw new BadRequestException("Beneficiary must have id");

        if (beneficiary.nickname() == null || beneficiary.nickname().isEmpty())
            throw new BadRequestException("Beneficiary cannot be blank");

        var sqlQuery = """
                UPDATE beneficiaries
                SET nickname = ?
                WHERE id = ?
                """;

        this.jdbcTemplate.update(sqlQuery, beneficiary.nickname(), beneficiary.id());

        return this.findById(beneficiary.id());
    }

    @Override
    public List<Beneficiary> findByUserId(Long userId) {
        var sqlQuery = """
                SELECT id, user_id, recipient_account_id,
                nickname, created_at
                FROM beneficiaries
                WHERE user_id = ?
                """;

        return Collections.unmodifiableList(this.jdbcTemplate.query(sqlQuery, rowMapper, userId));
    }

    @Override
    public Beneficiary findById(Long id) throws NotFoundException {
        var sqlQuery = """
                SELECT id, user_id, recipient_account_id,
                nickname, created_at
                FROM beneficiaries
                WHERE id = ?
                """;

        try {
            return this.jdbcTemplate.queryForObject(sqlQuery, rowMapper, id);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Beneficiary with id " + id + " not found");
        }
    }

    @Override
    public void deleteBeneficiary(Long id) {
        this.jdbcTemplate.update("DELETE FROM beneficiaries WHERE id = ?", id);
    }

    @Override
    public void deleteByUserId(Long userId) {
        this.jdbcTemplate.update("DELETE FROM beneficiaries WHERE user_id = ?", userId);
    }
}
