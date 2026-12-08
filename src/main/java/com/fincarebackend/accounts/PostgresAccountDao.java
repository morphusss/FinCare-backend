package com.fincarebackend.accounts;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

@Repository
public class PostgresAccountDao implements AccountDao {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Account> rowMapper = (rs, rowNum) -> Account.fromResultSet(rs, "");

    public PostgresAccountDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Account createAccount(Account account) throws BadRequestException {
        if (account == null)
            throw new BadRequestException("Account cannot be null");

        var sqlQuery = """
                INSERT INTO accounts
                (user_id, account_number, currency, balance, status)
                VALUES
                (?, ?, CAST(? AS account_currency), ?, CAST(? AS account_status))
                RETURNING *
                """;

        try {
            return this.jdbcTemplate.queryForObject(
                    sqlQuery,
                    rowMapper,
                    account.userId(),
                    account.accountNumber(),
                    String.valueOf(account.currency()),
                    account.balance(),
                    String.valueOf(account.status())
            );
        } catch (DuplicateKeyException e) {
            throw new BadRequestException("Account with this account number " + account.accountNumber() + " already exists");
        }
    }

    @Override
    public Account changeBalance(Long accountId, BigDecimal amount) throws NotFoundException {
        var sqlQuery = """
                UPDATE accounts
                SET balance = balance + ?
                WHERE id = ?
                RETURNING *
                """;

        try {
            return this.jdbcTemplate.queryForObject(sqlQuery, rowMapper, amount, accountId);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Account with id " + accountId + " not found");
        }
    }

    @Override
    public Account findById(Long accountId) throws NotFoundException {
        try {
            return this.jdbcTemplate.queryForObject("SELECT * FROM accounts WHERE id = ?", rowMapper, accountId);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Account with id " + accountId + " not found");
        }
    }

    @Override
    public Account findByAccountNumber(String accountNumber) throws NotFoundException{
        try {
            return this.jdbcTemplate.queryForObject(
                    "SELECT * FROM accounts WHERE account_number = ?",
                    rowMapper,
                    accountNumber);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Account with account number " + accountNumber + " not found");
        }
    }

    @Override
    public List<Account> findByUserId(Long userId) {
        return Collections.unmodifiableList(this.jdbcTemplate.query("SELECT * FROM accounts WHERE user_id = ?", rowMapper, userId));
    }

    @Override
    public List<Account> findAll() {
        return Collections.unmodifiableList(this.jdbcTemplate.query("SELECT * FROM accounts", rowMapper));
    }

    @Override
    public boolean existsByAccountNumber(String accountNumber) {
        return Boolean.TRUE.equals(
                this.jdbcTemplate.queryForObject(
                        "SELECT EXISTS(SELECT 1 FROM accounts WHERE account_number = ?)",
                        Boolean.class,
                        accountNumber));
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
        try {
            return this.jdbcTemplate.queryForObject("UPDATE accounts SET status = 'ACTIVE' WHERE id = ? RETURNING *",
                    rowMapper,
                    accountId);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Account with id " + accountId + " not found");
        }
    }
}
