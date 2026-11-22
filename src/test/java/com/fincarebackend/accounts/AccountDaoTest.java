package com.fincarebackend.accounts;

import com.TestFactory;
import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public abstract class AccountDaoTest {

    protected AccountDao accountDao;
    protected Long testUserId;

    protected String uniqueAccountNumber() {
        return "SK" + TestFactory.uniqueSuffix();
    }

    protected Account account(String accountNumber) {
        return new Account(
                null,
                testUserId,
                accountNumber,
                Account.Currency.EUR,
                new BigDecimal("100.00"),
                Account.Status.ACTIVE
        );
    }

    protected Account account(String accountNumber, Account.Currency currency, BigDecimal balance, Account.Status status) {
        return new Account(
                null,
                testUserId,
                accountNumber,
                currency,
                balance,
                status
        );
    }

    @Test
    void createValidAccountSavesAndGeneratesId() throws BadRequestException {
        String accountNumber = uniqueAccountNumber();
        var newAccount = account(accountNumber);

        var created = accountDao.createAccount(newAccount);

        assertNotNull(created);
        assertNotNull(created.id());
        assertTrue(created.id() > 0);
        assertEquals(testUserId, created.userId());
        assertEquals(accountNumber, created.accountNumber());
    }

    @Test
    void createNullAccountThrowsBadRequestException() {
        assertThrows(BadRequestException.class, () -> accountDao.createAccount(null));
    }

    @Test
    void createDuplicateAccountNumberThrowsIllegalArgumentException() throws BadRequestException {
        String duplicateNumber = uniqueAccountNumber();
        accountDao.createAccount(account(duplicateNumber));

        assertThrows(BadRequestException.class, () -> accountDao.createAccount(account(duplicateNumber)));
    }

    @Test
    void findByIdExistingAccountReturnsAllPersistedFields() throws BadRequestException, NotFoundException {
        String accountNumber = uniqueAccountNumber();
        var toCreate = account(
                accountNumber,
                Account.Currency.USD,
                new BigDecimal("250.50"),
                Account.Status.PENDING
        );
        var created = accountDao.createAccount(toCreate);

        var found = accountDao.findById(created.id());

        assertEquals(created.id(), found.id());
        assertEquals(testUserId, found.userId());
        assertEquals(accountNumber, found.accountNumber());
        assertEquals(Account.Currency.USD, found.currency());
        assertEquals(0, new BigDecimal("250.50").compareTo(found.balance()));
        assertEquals(Account.Status.PENDING, found.status());
        assertNotNull(found.createdAt());
    }

    @Test
    void findByIdMissingAccountThrowsNotFoundException() {
        Long nonExistentId = 999_999_999L;

        assertThrows(NotFoundException.class, () -> accountDao.findById(nonExistentId));
    }

    @Test
    void changeBalancePositiveAndNegativeAmountsReturnsUpdatedAccount() throws BadRequestException, NotFoundException {
        var created = accountDao.createAccount(account(uniqueAccountNumber(), Account.Currency.EUR, new BigDecimal("100.00"), Account.Status.ACTIVE));

        var afterCredit = accountDao.changeBalance(created.id(), new BigDecimal("50.00"));
        var afterDebit = accountDao.changeBalance(created.id(), new BigDecimal("-30.25"));

        assertEquals(0, new BigDecimal("150.00").compareTo(afterCredit.balance()));
        assertEquals(0, new BigDecimal("119.75").compareTo(afterDebit.balance()));
        assertEquals(0, new BigDecimal("119.75").compareTo(accountDao.findById(created.id()).balance()));
    }

    @Test
    void changeBalanceMissingAccountThrowsNotFoundException() {
        Long nonExistentId = 999_999_999L;

        assertThrows(NotFoundException.class, () -> accountDao.changeBalance(nonExistentId, new BigDecimal("50.00")));
    }

    @Test
    void enumMappingAllCurrenciesAndStatusesPersistAndReadAccurately() throws BadRequestException, NotFoundException {
        var eurPending = accountDao.createAccount(account(uniqueAccountNumber(), Account.Currency.EUR, BigDecimal.TEN, Account.Status.PENDING));
        var usdFrozen = accountDao.createAccount(account(uniqueAccountNumber(), Account.Currency.USD, BigDecimal.TEN, Account.Status.FROZEN));
        var uahClosed = accountDao.createAccount(account(uniqueAccountNumber(), Account.Currency.UAH, BigDecimal.TEN, Account.Status.CLOSED));
        var eurActive = accountDao.createAccount(account(uniqueAccountNumber(), Account.Currency.EUR, BigDecimal.TEN, Account.Status.ACTIVE));

        assertEquals(Account.Currency.EUR, accountDao.findById(eurPending.id()).currency());
        assertEquals(Account.Status.PENDING, accountDao.findById(eurPending.id()).status());

        assertEquals(Account.Currency.USD, accountDao.findById(usdFrozen.id()).currency());
        assertEquals(Account.Status.FROZEN, accountDao.findById(usdFrozen.id()).status());

        assertEquals(Account.Currency.UAH, accountDao.findById(uahClosed.id()).currency());
        assertEquals(Account.Status.CLOSED, accountDao.findById(uahClosed.id()).status());

        assertEquals(Account.Currency.EUR, accountDao.findById(eurActive.id()).currency());
        assertEquals(Account.Status.ACTIVE, accountDao.findById(eurActive.id()).status());
    }

    @Test
    void closeActiveAccountUpdatesStatusToClosed() throws BadRequestException, NotFoundException {
        var activeAccount = accountDao.createAccount(account(uniqueAccountNumber()));

        accountDao.close(activeAccount.id());

        assertEquals(Account.Status.CLOSED, accountDao.findById(activeAccount.id()).status());
    }

    @Test
    void frozeActiveAccountUpdatesStatusToFrozen() throws BadRequestException, NotFoundException {
        var activeAccount = accountDao.createAccount(account(uniqueAccountNumber()));

        accountDao.froze(activeAccount.id());

        assertEquals(Account.Status.FROZEN, accountDao.findById(activeAccount.id()).status());
    }

    @Test
    void activateFrozenAccountUpdatesStatusToActive() throws BadRequestException, NotFoundException {
        var frozenAccount = accountDao.createAccount(account(uniqueAccountNumber(), Account.Currency.EUR, BigDecimal.TEN, Account.Status.FROZEN));

        Account activated = accountDao.activate(frozenAccount.id());

        assertEquals(Account.Status.ACTIVE, activated.status());
        assertEquals(Account.Status.ACTIVE, accountDao.findById(frozenAccount.id()).status());
    }

    @Test
    void findAllMultipleAccountsExistContainsCreatedAccounts() throws BadRequestException {
        var first = accountDao.createAccount(account(uniqueAccountNumber()));
        var second = accountDao.createAccount(account(uniqueAccountNumber()));

        List<Account> allAccounts = accountDao.findAll();

        assertTrue(allAccounts.size() >= 2);
        assertTrue(allAccounts.stream().anyMatch(a -> a.id().equals(first.id()) && a.accountNumber().equals(first.accountNumber())));
        assertTrue(allAccounts.stream().anyMatch(a -> a.id().equals(second.id()) && a.accountNumber().equals(second.accountNumber())));
    }

    @Test
    void createMultipleAccountsForSameUserInDifferentCurrenciesSucceeds() throws BadRequestException {
        var eurAccount = account(uniqueAccountNumber(), Account.Currency.EUR, new BigDecimal("100.00"), Account.Status.ACTIVE);
        var usdAccount = account(uniqueAccountNumber(), Account.Currency.USD, new BigDecimal("250.00"), Account.Status.ACTIVE);
        var uahAccount = account(uniqueAccountNumber(), Account.Currency.UAH, new BigDecimal("5000.00"), Account.Status.ACTIVE);

        var createdEur = accountDao.createAccount(eurAccount);
        var createdUsd = accountDao.createAccount(usdAccount);
        var createdUah = accountDao.createAccount(uahAccount);

        List<Account> userAccounts = accountDao.findAll().stream()
                .filter(a -> a.userId().equals(testUserId))
                .toList();

        assertEquals(3, userAccounts.size());
        assertTrue(userAccounts.stream().anyMatch(a -> a.id().equals(createdEur.id()) && a.currency() == Account.Currency.EUR));
        assertTrue(userAccounts.stream().anyMatch(a -> a.id().equals(createdUsd.id()) && a.currency() == Account.Currency.USD));
        assertTrue(userAccounts.stream().anyMatch(a -> a.id().equals(createdUah.id()) && a.currency() == Account.Currency.UAH));
    }

    @Test
    void createAccountDuplicateAccountNumberThrowsBadRequestException() throws BadRequestException {
        String sharedAccountNumber = uniqueAccountNumber();
        accountDao.createAccount(account(sharedAccountNumber));

        assertThrows(BadRequestException.class, () -> accountDao.createAccount(account(sharedAccountNumber)));
    }
}
