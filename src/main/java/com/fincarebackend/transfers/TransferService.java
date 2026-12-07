package com.fincarebackend.transfers;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import com.fincarebackend.UserNotFoundException;
import com.fincarebackend.WrongBalanceException;
import com.fincarebackend.accounts.Account;
import com.fincarebackend.accounts.AccountDao;
import com.fincarebackend.audits.AuditAction;
import com.fincarebackend.audits.AuditEntityType;
import com.fincarebackend.audits.AuditService;
import com.fincarebackend.transfers.exchange.ExchangeRateService;
import com.fincarebackend.users.User;
import com.fincarebackend.users.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class TransferService {

    private final TransferDao transferDao;

    private final AccountDao accountDao;

    private final UserService userService;

    private final ExchangeRateService exchangeRateService;

    private final AuditService auditService;

    public TransferService(TransferDao transferDao, AccountDao accountDao, UserService userService, ExchangeRateService exchangeRateService, AuditService auditService) {
        this.transferDao = transferDao;
        this.accountDao = accountDao;
        this.userService = userService;
        this.exchangeRateService = exchangeRateService;
        this.auditService = auditService;
    }

    @Transactional
    public TransferDto.TransferResponse transfer(TransferDto.TransferRequest request, Long userId)
            throws BadRequestException, UserNotFoundException, NotFoundException {
        if (request == null)
            throw new BadRequestException("Transfer request cannot be null");

        var senderUser = userService.getUserById(userId);
        if (!User.Status.ACTIVE.name().equals(senderUser.status()))
            throw new BadRequestException("Sender user is not active");

        var senderAccount = accountDao.findById(request.senderAccountId());
        verifyAccountOwnership(senderAccount.id(), senderUser.id());
        if (senderAccount.status() != Account.Status.ACTIVE)
            throw new BadRequestException("Sender account is not active");

        var recipientAccount = accountDao.findById(request.recipientAccountId());
        if (senderAccount.id().equals(recipientAccount.id()))
            throw new BadRequestException("Sender and recipient accounts cannot be the same");
        if (recipientAccount.status() != Account.Status.ACTIVE)
            throw new BadRequestException("Recipient account is not active");

        var recipientUser = userService.getUserById(recipientAccount.userId());
        if (!User.Status.ACTIVE.name().equals(recipientUser.status()))
            throw new BadRequestException("Recipient user is not active");

        BigDecimal sourceAmount = request.sourceAmount().setScale(2, RoundingMode.HALF_UP);
        if (senderAccount.balance().compareTo(sourceAmount) < 0)
            throw new WrongBalanceException("Account balance cannot be less than zero");

        if (sourceAmount.compareTo(BigDecimal.ZERO) <= 0)
            throw new WrongBalanceException("Valid source amount is required");

        var conversion = exchangeRateService.convert(
                sourceAmount,
                senderAccount.currency(),
                recipientAccount.currency());
        var destinationAmount = conversion.destinationAmount();

        accountDao.changeBalance(senderAccount.id(), senderAccount.balance().subtract(sourceAmount));
        accountDao.changeBalance(recipientAccount.id(), recipientAccount.balance().add(destinationAmount));

        var transfer = new Transfer(
                null,
                Transfer.Type.TRANSFER,
                senderAccount.id(),
                recipientAccount.id(),
                sourceAmount,
                destinationAmount,
                conversion.exchangeRate(),
                Transfer.Status.COMPLETED,
                request.referenceMessage()
        );

        var saved = transferDao.createTransfer(transfer);
        auditService.log(userId, AuditAction.TRANSFER_COMPLETED, AuditEntityType.TRANSFER, saved.id(),
                "Transferred " + sourceAmount + " " + senderAccount.currency() + " to account " + recipientAccount.id());
        return toTransferResponse(saved);
    }

    @Transactional
    public TransferDto.TransferResponse deposit(TransferDto.DepositRequest request, Long userId, Long adminAccountId)
            throws BadRequestException, NotFoundException, UserNotFoundException {
        if (request == null)
            throw new BadRequestException("Deposit request cannot be null");

        var user = userService.getUserById(userId);
        if (!User.Status.ACTIVE.name().equals(user.status()))
            throw new BadRequestException("User is not active");

        var recipientAccount = accountDao.findById(request.recipientAccountId());
        verifyAccountOwnership(recipientAccount.id(), userId);
        if (recipientAccount.status() != Account.Status.ACTIVE)
            throw new BadRequestException("Recipient account is not active");

        var amount = request.amount().setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Valid deposit amount is required");
        }

        accountDao.changeBalance(recipientAccount.id(), recipientAccount.balance().add(amount));

        var transfer = new Transfer(
                null,
                Transfer.Type.DEPOSIT,
                adminAccountId,
                recipientAccount.id(),
                amount,
                amount,
                BigDecimal.ONE,
                Transfer.Status.COMPLETED,
                "Deposit"
        );

        var saved = transferDao.createTransfer(transfer);
        auditService.log(userId, AuditAction.DEPOSIT_COMPLETED, AuditEntityType.TRANSFER,
                saved.id(), "Deposited " + amount + " " + recipientAccount.currency());
        return toTransferResponse(saved);
    }

    public List<TransferDto.TransferResponse> getAllByAccountId(Long accountId, Long userId)
            throws NotFoundException, BadRequestException {
        verifyAccountOwnership(accountId, userId);

        return transferDao.findByAccountId(accountId).stream()
                .map(this::toTransferResponse)
                .toList();
    }

    public List<TransferDto.TransferResponse> getTransfersBetweenAccounts(Long myAccountId, Long otherAccountId, Long userId)
            throws NotFoundException, BadRequestException {
        verifyAccountOwnership(myAccountId, userId);

        if (otherAccountId == null) {
            throw new BadRequestException("Other account ID is required");
        }

        accountDao.findById(otherAccountId);

        return transferDao.findBetweenAccounts(myAccountId, otherAccountId).stream()
                .map(this::toTransferResponse)
                .toList();
    }

    private void verifyAccountOwnership(Long accountId, Long userId)
            throws NotFoundException, BadRequestException {
        if (accountId == null) {
            throw new BadRequestException("Account ID is required");
        }

        var account = accountDao.findById(accountId);
        if (!account.userId().equals(userId)) {
            throw new BadRequestException("Account does not belong to this user");
        }
    }

    public List<TransferDto.TransferResponse> getAllTransfers() {
        return transferDao.findAll().stream()
                .map(this::toTransferResponse)
                .collect(Collectors.toList());
    }

    private TransferDto.TransferResponse toTransferResponse(Transfer transfer) {
        return new TransferDto.TransferResponse(
                transfer.id(),
                String.valueOf(transfer.type()),
                transfer.senderAccountId(),
                transfer.recipientAccountId(),
                transfer.sourceAmount(),
                transfer.destinationAmount(),
                transfer.exchangeRate(),
                String.valueOf(transfer.status()),
                transfer.failureMessage(),
                transfer.referenceMessage(),
                transfer.createdAt()
        );
    }

}
