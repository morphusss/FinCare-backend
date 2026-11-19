package com.fincarebackend.accounts;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.math.BigDecimal;
import java.sql.Statement;
import java.util.Collections;
import java.util.List;

public class PostgresAccountDao implements AccountDao {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Account> rowMapper = (rs, rowNum) -> Account.fromResultSet(rs, "");

    public PostgresAccountDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Account create(Account account) throws BadRequestException, NotFoundException {
        if (account == null)
            throw new BadRequestException("Account cannot be null");

        var sqlQuery = """
                INSERT INTO accounts
                (user_id, account_number, currency, balance, status)
                VALUES
                (?, ?, ?, ?, ?)
                """;

        var key = new GeneratedKeyHolder();

        try {
        this.jdbcTemplate.update(conn -> {
           var prepStatement = conn.prepareStatement(sqlQuery, Statement.RETURN_GENERATED_KEYS);
           prepStatement.setLong(1, account.userId());
           prepStatement.setString(2, account.accountNumber());
           prepStatement.setString(3, String.valueOf(account.currency()));
           prepStatement.setBigDecimal(4, account.balance());
           prepStatement.setString(5, String.valueOf(account.status()));
           return prepStatement;
        }, key);
        } catch (DuplicateKeyException e) {
            throw new BadRequestException("Account with this unique value already exists", e);
        }

        Number id = (Number) key.getKeys().get("id");
        Long accountId = id.longValue();
        return this.findById(accountId);
    }

    @Override
    public Account update(Account account) throws BadRequestException, NotFoundException {
        if (account == null)
            throw new BadRequestException("Account cannot be null");

        if (account.id() == null || account.id().equals(0L))
            throw new BadRequestException("Account must have id");

        var sqlQuery = """
                UPDATE accounts
                SET balance = ?, status = ?
                WHERE id = ?
                """;

        this.jdbcTemplate.update(
                sqlQuery,
                account.balance(),
                account.status().toString(),
                account.id()
        );

        return findById(account.id());
    }

    @Override
    public int changeBalance(Long accountId, BigDecimal amount) throws BadRequestException, NotFoundException {
        var sqlQuery = """
                UPDATE accounts
                SET balance = balance + ?
                WHERE id = ?
                """;

        return this.jdbcTemplate.update(sqlQuery, amount, accountId);
    }

    @Override
    public Account findById(Long accountId) throws NotFoundException {
        var sqlQuery = """
                SELECT id, user_id, account_number,
                currency, balance, status, created_at
                FROM accounts
                WHERE id = ?
                """;

        try {
            return this.jdbcTemplate.queryForObject(sqlQuery, rowMapper, accountId);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Account with id " + accountId + " not found");
        }
    }

    @Override
    public List<Account> findAll() {
        var sqlQuery = """
                SELECT id, user_id, account_number,
                currency, balance, status, created_at
                FROM accounts
                """;

        return Collections.unmodifiableList(this.jdbcTemplate.query(sqlQuery, rowMapper));
    }

    @Override
    public void close(Long accountId) {
        this.jdbcTemplate.update("UPDATE accounts SET status = 'CLOSED' WHERE id = ?", accountId);
    }

    @Override
    public void froze(Long accountId) {
        this.jdbcTemplate.update("UPDATE accounts SET status = 'FROZEN' WHERE id = ?", accountId);
    }

    @Override
    public Account activate(Long accountId) throws NotFoundException {
        this.jdbcTemplate.update("UPDATE accounts SET status = 'ACTIVE' WHERE id = ?", accountId);
        return this.findById(accountId);
    }
}
