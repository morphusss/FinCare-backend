package com.fincarebackend.transfers;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;

import java.util.List;

public interface TransferDao {

    Transfer createTransfer(Transfer transfer) throws BadRequestException;

    Transfer updateStatus(Long transferId, Transfer.Status status) throws BadRequestException, NotFoundException;

    Transfer updateStatusWithFailureReason(Long transferId, Transfer.Status status, String failureReason) throws BadRequestException, NotFoundException;

    Transfer findById(Long transferId) throws NotFoundException;

    List<Transfer> findByAccountId(Long accountId);

    List<Transfer> findBetweenAccounts(Long firstAccountId, Long secondAccountId);

    List<Transfer> findAll();
}
