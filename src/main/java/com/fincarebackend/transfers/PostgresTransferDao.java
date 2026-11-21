package com.fincarebackend.transfers;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.sql.Statement;
import java.util.Collections;
import java.util.List;

public class PostgresTransferDao implements TransferDao {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Transfer> rowMapper = (rs, rowNum) -> Transfer.fromResultSet(rs, "");

    public PostgresTransferDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Transfer createTransfer(Transfer transfer) throws BadRequestException, NotFoundException {
        if (transfer == null) {
            throw new BadRequestException("Transfer cannot be null");
        }

        if (transfer.type() == null || transfer.status() == null) {
            throw new BadRequestException("Transfer type and status cannot be null");
        }

        var sqlQuery = """
                INSERT INTO transfers
                (type, sender_account_id, recipient_account_id, source_amount,
                destination_amount, applied_exchange_rate, status,
                failure_message, reference_message)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        var key = new GeneratedKeyHolder();

        this.jdbcTemplate.update(conn -> {
            var prepStatement = conn.prepareStatement(sqlQuery, Statement.RETURN_GENERATED_KEYS);
            prepStatement.setString(1, String.valueOf(transfer.type()));
            prepStatement.setLong(2, transfer.senderId());
            prepStatement.setLong(3, transfer.recipientId());
            prepStatement.setBigDecimal(4, transfer.sourceAmount());
            prepStatement.setBigDecimal(5, transfer.destinationAmount());
            prepStatement.setBigDecimal(6, transfer.exchangeRate());
            prepStatement.setString(7, String.valueOf(transfer.status()));
            prepStatement.setString(8, transfer.failureMessage());
            prepStatement.setString(9, transfer.referenceMessage());
            return prepStatement;
        }, key);

        Number id = (Number) key.getKeys().get("id");
        Long transferId = id.longValue();
        return findById(transferId);
    }

    @Override
    public Transfer findById(Long transferId) throws NotFoundException {
        var sqlQuery = """
                SELECT id, type, sender_account_id, recipient_account_id, source_amount,
                destination_amount, applied_exchange_rate, status, failure_message,
                reference_message, created_at
                FROM transfers
                WHERE id = ?
                """;

        try {
            return this.jdbcTemplate.queryForObject(sqlQuery, rowMapper, transferId);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Transfer with id " + transferId + " not found");
        }
    }

    @Override
    public List<Transfer> findBySenderAccountId(Long senderAccountId) {
        var sqlQuery = """
                SELECT id, type, sender_account_id, recipient_account_id, source_amount,
                destination_amount, applied_exchange_rate, status, failure_message,
                reference_message, created_at
                FROM transfers
                WHERE sender_account_id = ?
                """;

        return Collections.unmodifiableList(this.jdbcTemplate.query(sqlQuery, rowMapper, senderAccountId));
    }

    @Override
    public List<Transfer> findByReceiverAccountId(Long receiverAccountId) {
        var sqlQuery = """
                SELECT id, type, sender_account_id, recipient_account_id, source_amount,
                destination_amount, applied_exchange_rate, status, failure_message,
                reference_message, created_at
                FROM transfers
                WHERE recipient_account_id = ?
                """;

        return Collections.unmodifiableList(this.jdbcTemplate.query(sqlQuery, rowMapper, receiverAccountId));
    }

    @Override
    public Transfer updateStatus(Long transferId, Transfer.Status status) throws BadRequestException, NotFoundException {
        if (status == null) {
            throw new BadRequestException("Status cannot be null");
        }

        var sqlQuery = """
                UPDATE transfers
                SET status = ?
                WHERE id = ?
                RETURNING id, type, sender_account_id, recipient_account_id, source_amount,
                destination_amount, applied_exchange_rate, status, failure_message,
                reference_message, created_at
                """;

        try {
            return this.jdbcTemplate.queryForObject(sqlQuery, rowMapper, status.name(), transferId);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Transfer with id " + transferId + " not found");
        }
    }

    @Override
    public Transfer updateStatusWithFailureReason(Long transferId, Transfer.Status status, String failureReason) throws BadRequestException, NotFoundException {
        if (status == null) {
            throw new BadRequestException("Status cannot be null");
        }

        var sqlQuery = """
                UPDATE transfers
                SET status = ?,
                failure_message = ?
                WHERE id = ?
                RETURNING id, type, sender_account_id, recipient_account_id, source_amount,
                destination_amount, applied_exchange_rate, status, failure_message,
                reference_message, created_at
                """;

        try {
            return this.jdbcTemplate.queryForObject(sqlQuery, rowMapper, status.name(), failureReason, transferId);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Transfer with id " + transferId + " not found");
        }
    }
}
