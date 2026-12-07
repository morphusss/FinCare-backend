package com.fincarebackend.accounts;

import com.fincarebackend.*;
import com.fincarebackend.audits.AuditAction;
import com.fincarebackend.audits.AuditEntityType;
import com.fincarebackend.audits.AuditService;
import com.fincarebackend.users.User;
import com.fincarebackend.users.UserDto;
import com.fincarebackend.users.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.List;

@Service
public class AccountService {

    private final AccountDao accountDao;

    private final UserService userService;

    private final AuditService auditService;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String COUNTRY_CODE = "FC";
    private static final String BANK_CODE = "0777";

    public AccountService(AccountDao accountDao, UserService userService, AuditService auditService) {
        this.accountDao = accountDao;
        this.userService = userService;
        this.auditService = auditService;
    }

    @Transactional(rollbackFor = Exception.class)
    public AccountDto.AccountResponse createAccount(AccountDto.CreateAccountRequest request, Long userId)
            throws BadRequestException, UserNotFoundException {
        if (request == null)
            throw new BadRequestException("Request is required");

        UserDto.UserResponse user = userService.getUserById(userId);

        if (!User.Status.ACTIVE.name().equals(user.status()))
            throw new BadRequestException("User must be active");

        var newAccount = new Account(
                null,
                userId,
                generateAccountNumber(),
                request.currency(),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), // 0.00
                Account.Status.PENDING
        );

        var saved = accountDao.createAccount(newAccount);
        auditService.log(userId, AuditAction.ACCOUNT_CREATED, AuditEntityType.ACCOUNT,
                saved.id(), "Created " + saved.currency() + " account");
        return toAccountResponse(saved);
    }

    private String generateAccountNumber() {
        String accountNumber;

        do {
            int checkDigits = 10 + RANDOM.nextInt(90);
            long firstPart = 10_000_000L + RANDOM.nextLong(90_000_000L);
            long secondPart = 10_000_000L + RANDOM.nextLong(90_000_000L);
            accountNumber = COUNTRY_CODE + checkDigits + BANK_CODE + firstPart + secondPart;
        } while (accountDao.existsByAccountNumber(accountNumber));

        return accountNumber;
    }

    @Transactional(rollbackFor = Exception.class)
    public AccountDto.AccountResponse activateAccount(Long accountId) throws NotFoundException, BadRequestException {
        if (accountId == null)
            throw new BadRequestException("Account id is required");

        var account = rawFindById(accountId);

        if (account.status() == Account.Status.ACTIVE)
            throw new BadRequestException("Account is already active");

        if (account.status() == Account.Status.CLOSED)
            throw new BadRequestException("Account cannot be closed");

        var updated = accountDao.activate(account.id());
        auditService.log(updated.userId(), AuditAction.ACCOUNT_ACTIVATED,
                AuditEntityType.ACCOUNT, updated.id(), "Account activated");
        return toAccountResponse(updated);
    }

    @Transactional(rollbackFor = Exception.class)
    public AccountDto.AccountResponse closeAccount(Long accountId, Long userId)
            throws UserNotFoundException, AccountNotFoundException, BadRequestException {
        userService.getUserById(userId);
        var account = this.getAccountById(accountId, userId);

        if (account.balance().compareTo(BigDecimal.ZERO) != 0)
            throw new WrongBalanceException("Account balance must be zero to close the account");

        accountDao.close(accountId);
        auditService.log(userId, AuditAction.ACCOUNT_CLOSED, AuditEntityType.ACCOUNT,
                accountId, "Account closed");
        return this.getAccountById(accountId, userId);
    }

    @Transactional(rollbackFor = Exception.class)
    public AccountDto.AdminAccountResponse freezeAccount(Long accountId) throws AccountNotFoundException, BadRequestException {
        var account = rawFindById(accountId);

        if (account.status() != Account.Status.ACTIVE)
            throw new BadRequestException("Account must be active");

        accountDao.froze(accountId);
        var frozen = rawFindById(account.id());
        auditService.log(frozen.userId(), AuditAction.ACCOUNT_FROZEN,
                AuditEntityType.ACCOUNT, frozen.id(), "Account frozen");
        return toAdminAccountResponse(frozen);
    }

    public List<AccountDto.AccountResponse> getUserAccounts(Long userId) throws UserNotFoundException {
        userService.getUserById(userId);

        return accountDao.findByUserId(userId).stream()
                .map(this::toAccountResponse)
                .toList();
    }

    public AccountDto.AccountResponse getAccountById(Long accountId, Long userId) throws AccountNotFoundException,
            UserNotFoundException, BadRequestException {
        var account = rawFindById(accountId);
        var user = userService.getUserById(userId);

        if (!account.userId().equals(user.id()))
            throw new BadRequestException("User with id " + userId + " is not owner of account with id " + accountId);

        return toAccountResponse(account);
    }

    private Account rawFindById(Long accountId) throws AccountNotFoundException {
        try {
            return accountDao.findById(accountId);
        } catch (NotFoundException e) {
            throw new AccountNotFoundException("Account with id " + accountId + " not found");
        }
    }

    public AccountDto.AccountResponse getAccountByNumber(String accountNumber, Long userId)
            throws AccountNotFoundException, BadRequestException, UserNotFoundException {
        if (accountNumber == null || accountNumber.isBlank()) {
            throw new BadRequestException("Account number is required");
        }

        var user = userService.getUserById(userId);
        Account account;

        try {
            var number = accountNumber.replaceAll("\\s+", "").toUpperCase();
            account = accountDao.findByAccountNumber(number);
        } catch (NotFoundException e) {
            throw new AccountNotFoundException("Account with account number " + accountNumber + " not found");
        }

        if (!account.userId().equals(user.id()))
            throw new BadRequestException("User does not have access to this account");

        return toAccountResponse(account);
    }

    public List<AccountDto.AdminAccountResponse> getAllAccounts() {
        return accountDao.findAll().stream()
                .map(this::toAdminAccountResponse)
                .toList();
    }

    private AccountDto.AccountResponse toAccountResponse(Account account) {
        return new AccountDto.AccountResponse(
                account.id(),
                account.userId(),
                account.accountNumber(),
                String.valueOf(account.currency()),
                account.balance(),
                String.valueOf(account.status())
        );
    }

    private AccountDto.AdminAccountResponse toAdminAccountResponse(Account account) {
        return new AccountDto.AdminAccountResponse(
                account.id(),
                account.userId(),
                account.accountNumber(),
                String.valueOf(account.currency()),
                account.balance(),
                String.valueOf(account.status()),
                account.createdAt()
        );
    }
}
