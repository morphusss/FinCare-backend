package com.fincarebackend.transfers;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;

@Repository
public class PostgresTransferDao implements TransferDao {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Transfer> rowMapper = (rs, rowNum) -> Transfer.fromResultSet(rs, "");

    public PostgresTransferDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Transfer createTransfer(Transfer transfer) throws BadRequestException {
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
                VALUES (CAST(? AS transfer_type), ?, ?, ?, ?, ?, CAST(? AS transfer_status), ?, ?)
                RETURNING *
                """;


        return this.jdbcTemplate.queryForObject(
                sqlQuery,
                rowMapper,
                String.valueOf(transfer.type()),
                transfer.senderAccountId(),
                transfer.recipientAccountId(),
                transfer.sourceAmount(),
                transfer.destinationAmount(),
                transfer.exchangeRate(),
                String.valueOf(transfer.status()),
                transfer.failureMessage(),
                transfer.referenceMessage()
        );
    }

    @Override
    public Transfer updateStatus(Long transferId, Transfer.Status status) throws BadRequestException, NotFoundException {
        if (status == null) {
            throw new BadRequestException("Status cannot be null");
        }

        var sqlQuery = """
                UPDATE transfers
                SET status = CAST(? AS transfer_status)
                WHERE id = ?
                RETURNING *
                """;

        try {
            return this.jdbcTemplate.queryForObject(sqlQuery, rowMapper, String.valueOf(status), transferId);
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
                SET status = CAST(? AS transfer_status),
                failure_message = ?
                WHERE id = ?
                RETURNING *
                """;

        try {
            return this.jdbcTemplate.queryForObject(sqlQuery, rowMapper, String.valueOf(status), failureReason, transferId);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Transfer with id " + transferId + " not found");
        }
    }

    @Override
    public Transfer findById(Long transferId) throws NotFoundException {
        try {
            return this.jdbcTemplate.queryForObject("SELECT * FROM transfers WHERE id = ?", rowMapper, transferId);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Transfer with id " + transferId + " not found");
        }
    }

    @Override
    public List<Transfer> findByAccountId(Long accountId) {
        var sqlQuery = """
                SELECT * FROM transfers
                WHERE sender_account_id = ? OR recipient_account_id = ?
                ORDER BY created_at DESC, id DESC
                """;

        return Collections.unmodifiableList(this.jdbcTemplate.query(
                sqlQuery,
                rowMapper,
                accountId,
                accountId));
    }

    @Override
    public List<Transfer> findBetweenAccounts(Long firstAccountId, Long secondAccountId) {
        var sqlQuery = """
                SELECT * FROM transfers
                WHERE (sender_account_id = ? AND recipient_account_id = ?)
                   OR (sender_account_id = ? AND recipient_account_id = ?)
                ORDER BY created_at ASC, id ASC
                """;

        return Collections.unmodifiableList(this.jdbcTemplate.query(
                sqlQuery,
                rowMapper,
                firstAccountId,
                secondAccountId,
                secondAccountId,
                firstAccountId));
    }

    @Override
    public List<Transfer> findAll() {
        return Collections.unmodifiableList(this.jdbcTemplate.query(
                "SELECT * FROM transfers",
                rowMapper));
    }
}
