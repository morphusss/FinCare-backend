package com.fincarebackend.transfers;

import com.TestFactory;
import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public abstract class TransferDaoTest {

    protected TransferDao transferDao;
    protected Long senderAccountId;
    protected Long recipientAccountId;
    protected Long thirdAccountId;

    protected String uniqueReference() {
        return "REF-" + TestFactory.uniqueSuffix();
    }

    protected Transfer transfer(String referenceMessage) {
        return new Transfer(null, Transfer.Type.TRANSFER, senderAccountId,
                recipientAccountId, new BigDecimal("100.00"),
                new BigDecimal("100.00"), new BigDecimal("1.000000"),
                Transfer.Status.PENDING, referenceMessage
        );
    }

    protected Transfer transfer(Transfer.Type type, Long fromAccountId,
                                Long toAccountId, BigDecimal sourceAmount, BigDecimal destinationAmount,
                                BigDecimal exchangeRate, Transfer.Status status, String failureMessage,
                                String referenceMessage
    ) {
        return new Transfer(null, type, fromAccountId, toAccountId,
                sourceAmount, destinationAmount, exchangeRate, status,
                failureMessage, referenceMessage, null
        );
    }

    @Test
    void createTransferValidTransferSavesAndGeneratesId() throws BadRequestException {
        String reference = uniqueReference();
        var newTransfer = transfer(reference);

        var created = transferDao.createTransfer(newTransfer);

        assertNotNull(created);
        assertNotNull(created.id());
        assertTrue(created.id() > 0);
        assertEquals(reference, created.referenceMessage());
    }

    @Test
    void createTransferNullTransferThrowsBadRequestException() {
        assertThrows(BadRequestException.class, () -> transferDao.createTransfer(null));
    }

    @Test
    void findByIdExistingTransferReturnsAllPersistedFields() throws BadRequestException, NotFoundException {
        String reference = uniqueReference();
        var toCreate = transfer(
                Transfer.Type.TRANSFER,
                senderAccountId,
                recipientAccountId,
                new BigDecimal("100.00"),
                new BigDecimal("108.50"),
                new BigDecimal("1.085000"),
                Transfer.Status.FAILED,
                "Insufficient funds",
                reference
        );
        var created = transferDao.createTransfer(toCreate);

        var found = transferDao.findById(created.id());

        assertEquals(created.id(), found.id());
        assertEquals(Transfer.Type.TRANSFER, found.type());
        assertEquals(senderAccountId, found.senderAccountId());
        assertEquals(recipientAccountId, found.recipientAccountId());
        assertEquals(0, new BigDecimal("100.00").compareTo(found.sourceAmount()));
        assertEquals(0, new BigDecimal("108.50").compareTo(found.destinationAmount()));
        assertEquals(0, new BigDecimal("1.085000").compareTo(found.exchangeRate()));
        assertEquals(Transfer.Status.FAILED, found.status());
        assertEquals("Insufficient funds", found.failureMessage());
        assertEquals(reference, found.referenceMessage());
        assertNotNull(found.createdAt());
    }

    @Test
    void findByIdMissingTransferThrowsNotFoundException() {
        Long nonExistentId = 999_999_999L;

        assertThrows(NotFoundException.class, () -> transferDao.findById(nonExistentId));
    }

    @Test
    void updateStatusExistingTransferUpdatesStatusAndReturnsUpdatedTransfer() throws BadRequestException, NotFoundException {
        var created = transferDao.createTransfer(transfer(uniqueReference()));

        var updated = transferDao.updateStatus(created.id(), Transfer.Status.COMPLETED);
        var reloaded = transferDao.findById(created.id());

        assertEquals(Transfer.Status.COMPLETED, updated.status());
        assertEquals(Transfer.Status.COMPLETED, reloaded.status());
    }

    @Test
    void updateStatusMissingTransferThrowsNotFoundException() {
        Long nonExistentId = 999_999_999L;

        assertThrows(NotFoundException.class, () -> transferDao.updateStatus(nonExistentId, Transfer.Status.COMPLETED));
    }

    @Test
    void updateStatusWithFailureReasonExistingTransferUpdatesStatusAndFailureMessage() throws BadRequestException, NotFoundException {
        var created = transferDao.createTransfer(transfer(uniqueReference()));
        String reason = "Account is frozen";

        var updated = transferDao.updateStatusWithFailureReason(created.id(), Transfer.Status.FAILED, reason);
        var reloaded = transferDao.findById(created.id());

        assertEquals(Transfer.Status.FAILED, updated.status());
        assertEquals(reason, updated.failureMessage());
        assertEquals(Transfer.Status.FAILED, reloaded.status());
        assertEquals(reason, reloaded.failureMessage());
    }

    @Test
    void updateStatusWithFailureReasonMissingTransferThrowsNotFoundException() {
        Long nonExistentId = 999_999_999L;

        assertThrows(
                NotFoundException.class,
                () -> transferDao.updateStatusWithFailureReason(nonExistentId, Transfer.Status.FAILED, "Timeout")
        );
    }

    @Test
    void enumMappingAllTypesAndStatusesPersistAndReadAccurately() throws BadRequestException, NotFoundException {
        var depositPending = transferDao.createTransfer(transfer(
                Transfer.Type.DEPOSIT,
                senderAccountId,
                recipientAccountId,
                new BigDecimal("50.00"),
                new BigDecimal("50.00"),
                BigDecimal.ONE,
                Transfer.Status.PENDING,
                null,
                uniqueReference()
        ));
        var transferCompleted = transferDao.createTransfer(transfer(
                Transfer.Type.TRANSFER,
                senderAccountId,
                recipientAccountId,
                new BigDecimal("75.00"),
                new BigDecimal("75.00"),
                BigDecimal.ONE,
                Transfer.Status.COMPLETED,
                null,
                uniqueReference()
        ));
        var transferFailed = transferDao.createTransfer(transfer(
                Transfer.Type.TRANSFER,
                senderAccountId,
                recipientAccountId,
                new BigDecimal("20.00"),
                new BigDecimal("20.00"),
                BigDecimal.ONE,
                Transfer.Status.FAILED,
                "Declined",
                uniqueReference()
        ));

        assertEquals(Transfer.Type.DEPOSIT, transferDao.findById(depositPending.id()).type());
        assertEquals(Transfer.Status.PENDING, transferDao.findById(depositPending.id()).status());

        assertEquals(Transfer.Type.TRANSFER, transferDao.findById(transferCompleted.id()).type());
        assertEquals(Transfer.Status.COMPLETED, transferDao.findById(transferCompleted.id()).status());

        assertEquals(Transfer.Type.TRANSFER, transferDao.findById(transferFailed.id()).type());
        assertEquals(Transfer.Status.FAILED, transferDao.findById(transferFailed.id()).status());
    }

    @Test
    void updateStatusNullStatusThrowsBadRequestException() throws BadRequestException {
        var created = transferDao.createTransfer(transfer(null));

        assertThrows(BadRequestException.class, () -> transferDao.updateStatus(created.id(), null));
    }

    @Test
    void findByAccountIdReturnsIncomingAndOutgoingOrderedByCreatedAtDesc() throws BadRequestException {
        var outgoing = transferDao.createTransfer(transfer(
                Transfer.Type.TRANSFER,
                senderAccountId,
                recipientAccountId,
                new BigDecimal("10.00"),
                new BigDecimal("10.00"),
                BigDecimal.ONE,
                Transfer.Status.COMPLETED,
                null,
                uniqueReference()
        ));
        var unrelated = transferDao.createTransfer(transfer(
                Transfer.Type.TRANSFER,
                recipientAccountId,
                thirdAccountId,
                new BigDecimal("15.00"),
                new BigDecimal("15.00"),
                BigDecimal.ONE,
                Transfer.Status.COMPLETED,
                null,
                uniqueReference()
        ));
        var incoming = transferDao.createTransfer(transfer(
                Transfer.Type.TRANSFER,
                thirdAccountId,
                senderAccountId,
                new BigDecimal("20.00"),
                new BigDecimal("20.00"),
                BigDecimal.ONE,
                Transfer.Status.COMPLETED,
                null,
                uniqueReference()
        ));

        List<Transfer> history = transferDao.findByAccountId(senderAccountId);

        assertEquals(2, history.size());
        assertEquals(incoming.id(), history.get(0).id());
        assertEquals(outgoing.id(), history.get(1).id());
        assertTrue(history.stream().noneMatch(t -> t.id().equals(unrelated.id())));
    }

    @Test
    void findBetweenAccountsReturnsBidirectionalHistoryOrderedByCreatedAtAsc() throws BadRequestException {
        var first = transferDao.createTransfer(transfer(
                Transfer.Type.TRANSFER,
                senderAccountId,
                recipientAccountId,
                new BigDecimal("10.00"),
                new BigDecimal("10.00"),
                BigDecimal.ONE,
                Transfer.Status.COMPLETED,
                null,
                uniqueReference()
        ));
        transferDao.createTransfer(transfer(
                Transfer.Type.TRANSFER,
                senderAccountId,
                thirdAccountId,
                new BigDecimal("25.00"),
                new BigDecimal("25.00"),
                BigDecimal.ONE,
                Transfer.Status.COMPLETED,
                null,
                uniqueReference()
        ));
        var second = transferDao.createTransfer(transfer(
                Transfer.Type.TRANSFER,
                recipientAccountId,
                senderAccountId,
                new BigDecimal("30.00"),
                new BigDecimal("30.00"),
                BigDecimal.ONE,
                Transfer.Status.COMPLETED,
                null,
                uniqueReference()
        ));

        List<Transfer> chatHistory = transferDao.findBetweenAccounts(senderAccountId, recipientAccountId);

        assertEquals(2, chatHistory.size());
        assertEquals(first.id(), chatHistory.get(0).id());
        assertEquals(second.id(), chatHistory.get(1).id());
    }
}
