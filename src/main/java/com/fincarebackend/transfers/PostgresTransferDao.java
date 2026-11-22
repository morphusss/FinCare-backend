package com.fincarebackend.transfers;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.Collections;
import java.util.List;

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
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING *
                """;


        return this.jdbcTemplate.queryForObject(
                sqlQuery,
                rowMapper,
                String.valueOf(transfer.type()),
                transfer.senderId(),
                transfer.recipientId(),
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
                SET status = ?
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
                SET status = ?,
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
    public List<Transfer> findBySenderAccountId(Long senderAccountId) {
        return Collections.unmodifiableList(this.jdbcTemplate.query(
                "SELECT * FROM transfers WHERE sender_account_id = ?",
                rowMapper,
                senderAccountId));
    }

    @Override
    public List<Transfer> findByReceiverAccountId(Long receiverAccountId) {
        return Collections.unmodifiableList(this.jdbcTemplate.query(
                "SELECT * FROM transfers WHERE recipient_account_id = ?",
                rowMapper,
                receiverAccountId));
    }
}
