package com.fincarebackend.transfers;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;

import java.util.List;

public interface TransferDao {

    Transfer createTransfer(Transfer transfer) throws BadRequestException, NotFoundException;

    Transfer findById(Long transferId) throws NotFoundException;

    List<Transfer> findBySenderAccountId(Long senderAccountId);

    List<Transfer> findByReceiverAccountId(Long receiverAccountId);

    Transfer updateStatus(Long transferId, Transfer.Status status) throws BadRequestException, NotFoundException;

    Transfer updateStatusWithFailureReason(Long transferId, Transfer.Status status, String failureReason) throws BadRequestException, NotFoundException;
}
