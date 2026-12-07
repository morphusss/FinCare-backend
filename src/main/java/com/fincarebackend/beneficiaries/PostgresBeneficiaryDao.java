package com.fincarebackend.beneficiaries;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;

@Repository
public class PostgresBeneficiaryDao implements BeneficiaryDao {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Beneficiary> rowMapper = (rs, rowNum) -> Beneficiary.fromResultSet(rs, "");

    public PostgresBeneficiaryDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Beneficiary createBeneficiary(Beneficiary beneficiary) throws BadRequestException {
        if (beneficiary == null)
            throw new BadRequestException("Beneficiary cannot be null");

        if (isBeneficiaryAlreadyExists(beneficiary.userId(), beneficiary.recipientId()))
            throw new BadRequestException("Beneficiary already exists");

        var sqlQuerry = """
                INSERT INTO beneficiaries
                (user_id, recipient_account_id, nickname)
                VALUES
                (?, ?, ?)
                RETURNING *
                """;

        return this.jdbcTemplate.queryForObject(
                sqlQuerry,
                rowMapper,
                beneficiary.userId(),
                beneficiary.recipientId(),
                beneficiary.nickname()
        );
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

        if (beneficiary.nickname() == null || beneficiary.nickname().isBlank())
            throw new BadRequestException("Beneficiary cannot be blank");

        var sqlQuery = """
                UPDATE beneficiaries
                SET nickname = ?
                WHERE id = ?
                RETURNING *
                """;

        try {
            return this.jdbcTemplate.queryForObject(
                    sqlQuery,
                    rowMapper,
                    beneficiary.nickname(),
                    beneficiary.id()
            );
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Beneficiary with id " + beneficiary.id() + " not found");
        }

    }

    @Override
    public List<Beneficiary> findByUserId(Long userId) {
        return Collections.unmodifiableList(this.jdbcTemplate.query(
                "SELECT * FROM beneficiaries WHERE user_id = ?",
                rowMapper,
                userId));
    }

    @Override
    public Beneficiary findById(Long id) throws NotFoundException {
        try {
            return this.jdbcTemplate.queryForObject("SELECT * FROM beneficiaries WHERE id = ?", rowMapper, id);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Beneficiary with id " + id + " not found");
        }
    }

    @Override
    public boolean existsByUserIdAndAccountId(Long userId, Long beneficiaryAccountId) {
        String sqlQuery = """
            SELECT EXISTS(
                SELECT 1
                FROM beneficiaries
                WHERE user_id = ? AND beneficiary_account_id = ?
            )
            """;

        Boolean exists = jdbcTemplate.queryForObject(sqlQuery, Boolean.class, userId, beneficiaryAccountId);
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public void delete(Long id) {
        this.jdbcTemplate.update("DELETE FROM beneficiaries WHERE id = ?", id);
    }

    @Override
    public void deleteByUserId(Long userId) {
        this.jdbcTemplate.update("DELETE FROM beneficiaries WHERE user_id = ?", userId);
    }
}
