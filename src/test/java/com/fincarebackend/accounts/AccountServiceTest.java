package com.fincarebackend.accounts;

import com.fincarebackend.*;
import com.fincarebackend.audits.AuditAction;
import com.fincarebackend.audits.AuditEntityType;
import com.fincarebackend.audits.AuditService;
import com.fincarebackend.users.UserDto;
import com.fincarebackend.users.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountDao accountDao;

    @Mock
    private UserService userService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private AccountService accountService;

    private UserDto.UserResponse activeUser(Long id) {
        return new UserDto.UserResponse(id, "john@example.com", "John", "Doe", "CUSTOMER", "ACTIVE");
    }

    private UserDto.UserResponse pendingUser(Long id) {
        return new UserDto.UserResponse(id, "john@example.com", "John", "Doe", "CUSTOMER", "PENDING");
    }

    private Account buildAccount(Long id, Long userId, String iban, Account.Currency currency, BigDecimal balance, Account.Status status) {
        return new Account(id, userId, iban, currency, balance, status, Instant.now());
    }


    @Test
    void createAccount_activeUser_generatesIbanWithZeroBalanceAndPendingStatus() throws UserNotFoundException, BadRequestException {
        var request = new AccountDto.CreateAccountRequest(Account.Currency.EUR);
        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountDao.createAccount(any(Account.class))).thenAnswer(inv -> {
            Account arg = inv.getArgument(0);
            return new Account(10L, arg.userId(), arg.accountNumber(), arg.currency(), arg.balance(), arg.status());
        });

        AccountDto.AccountResponse response = accountService.createAccount(request, 1L);

        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(accountDao).createAccount(captor.capture());
        var savedArg = captor.getValue();

        assertNull(savedArg.id());
        assertEquals(1L, savedArg.userId());
        assertTrue(savedArg.accountNumber().startsWith("FC"));
        assertEquals(24, savedArg.accountNumber().length());
        assertEquals(Account.Currency.EUR, savedArg.currency());
        assertEquals(new BigDecimal("0.00"), savedArg.balance());
        assertEquals(Account.Status.PENDING, savedArg.status());

        assertEquals(1L, response.userId());
        assertEquals("EUR", response.currency());
        assertEquals(new BigDecimal("0.00"), response.balance());
        verify(auditService).log(1L, AuditAction.ACCOUNT_CREATED, AuditEntityType.ACCOUNT, 10L, "Created EUR account");
    }

    @Test
    void createAccount_nullRequest_throwsBadRequestException() {
        assertThrows(BadRequestException.class, () -> accountService.createAccount(null, 1L));
        verifyNoInteractions(userService, accountDao);
    }

    @Test
    void createAccount_inactiveUser_throwsBadRequestException() throws UserNotFoundException, BadRequestException {
        var request = new AccountDto.CreateAccountRequest(Account.Currency.USD);
        when(userService.getUserById(1L)).thenReturn(pendingUser(1L));

        assertThrows(BadRequestException.class, () -> accountService.createAccount(request, 1L));
        verify(accountDao, never()).createAccount(any());
    }

    @Test
    void activateAccount_pendingAccount_activatesAccount() throws BadRequestException, NotFoundException {
        var pending = buildAccount(10L, 1L, "FC1207771234567812345678", Account.Currency.EUR, BigDecimal.ZERO, Account.Status.PENDING);
        var active = buildAccount(10L, 1L, "FC1207771234567812345678", Account.Currency.EUR, BigDecimal.ZERO, Account.Status.ACTIVE);

        when(accountDao.findById(10L)).thenReturn(pending);
        when(accountDao.activate(10L)).thenReturn(active);

        AccountDto.AccountResponse response = accountService.activateAccount(10L);

        assertEquals("FC1207771234567812345678", response.accountNumber());
        verify(accountDao).activate(10L);
        verify(auditService).log(1L, AuditAction.ACCOUNT_ACTIVATED, AuditEntityType.ACCOUNT, 10L, "Account activated");
    }

    @Test
    void activateAccount_nullId_throwsBadRequestException() {
        assertThrows(BadRequestException.class, () -> accountService.activateAccount(null));
        verifyNoInteractions(accountDao);
    }

    @Test
    void activateAccount_alreadyActive_throwsBadRequestException() throws NotFoundException {
        var active = buildAccount(10L, 1L, "FC1207771234567812345678", Account.Currency.EUR, BigDecimal.ZERO, Account.Status.ACTIVE);
        when(accountDao.findById(10L)).thenReturn(active);

        assertThrows(BadRequestException.class, () -> accountService.activateAccount(10L));
        verify(accountDao, never()).activate(any());
    }

    @Test
    void closeAccount_zeroBalanceAndOwner_closesAccount() throws NotFoundException, UserNotFoundException, BadRequestException {
        var active = buildAccount(10L, 1L, "FC1207771234567812345678", Account.Currency.UAH, new BigDecimal("0.00"), Account.Status.ACTIVE);
        var closed = buildAccount(10L, 1L, "FC1207771234567812345678", Account.Currency.UAH, new BigDecimal("0.00"), Account.Status.CLOSED);

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findById(10L)).thenReturn(active, closed);

        AccountDto.AccountResponse response = accountService.closeAccount(10L, 1L);

        verify(accountDao).close(10L);
        verify(auditService).log(1L, AuditAction.ACCOUNT_CLOSED, AuditEntityType.ACCOUNT, 10L, "Account closed");
        assertEquals("FC1207771234567812345678", response.accountNumber());
    }

    @Test
    void closeAccount_nonZeroBalance_throwsWrongBalanceException() throws UserNotFoundException, NotFoundException {
        var funded = buildAccount(10L, 1L, "FC1207771234567812345678", Account.Currency.EUR, new BigDecimal("50.00"), Account.Status.ACTIVE);

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findById(10L)).thenReturn(funded);

        assertThrows(WrongBalanceException.class, () -> accountService.closeAccount(10L, 1L));
        verify(accountDao, never()).close(any());
    }

    @Test
    void closeAccount_differentOwner_throwsBadRequestException() throws UserNotFoundException, NotFoundException {
        var otherUsersAccount = buildAccount(10L, 2L, "FC1207771234567812345678", Account.Currency.EUR, BigDecimal.ZERO, Account.Status.ACTIVE);

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findById(10L)).thenReturn(otherUsersAccount);

        assertThrows(BadRequestException.class, () -> accountService.closeAccount(10L, 1L));
        verify(accountDao, never()).close(any());
    }

    @Test
    void freezeAccount_activeAccount_freezesAndReturnsAdminResponse() throws NotFoundException, BadRequestException {
        var active = buildAccount(10L, 1L, "FC1207771234567812345678", Account.Currency.EUR, new BigDecimal("100.00"), Account.Status.ACTIVE);
        var frozen = buildAccount(10L, 1L, "FC1207771234567812345678", Account.Currency.EUR, new BigDecimal("100.00"), Account.Status.FROZEN);

        when(accountDao.findById(10L)).thenReturn(active, frozen);

        AccountDto.AdminAccountResponse response = accountService.freezeAccount(10L);

        verify(accountDao).froze(10L);
        verify(auditService).log(1L, AuditAction.ACCOUNT_FROZEN, AuditEntityType.ACCOUNT, 10L, "Account frozen");
        assertEquals("FROZEN", response.status());
    }

    @Test
    void freezeAccount_alreadyFrozen_throwsBadRequestException() throws NotFoundException {
        var frozen = buildAccount(10L, 1L, "FC1207771234567812345678", Account.Currency.EUR, new BigDecimal("100.00"), Account.Status.FROZEN);
        when(accountDao.findById(10L)).thenReturn(frozen);

        assertThrows(BadRequestException.class, () -> accountService.freezeAccount(10L));
        verify(accountDao, never()).froze(any());
    }

    @Test
    void getUserAccounts_validUser_returnsMappedAccounts() throws UserNotFoundException {
        var acc1 = buildAccount(10L, 1L, "FC1207771111111111111111", Account.Currency.EUR, new BigDecimal("10.00"), Account.Status.ACTIVE);
        var acc2 = buildAccount(11L, 1L, "FC1207772222222222222222", Account.Currency.USD, new BigDecimal("25.00"), Account.Status.ACTIVE);

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findByUserId(1L)).thenReturn(List.of(acc1, acc2));

        List<AccountDto.AccountResponse> responses = accountService.getUserAccounts(1L);

        assertEquals(2, responses.size());
        assertEquals("EUR", responses.get(0).currency());
        assertEquals("USD", responses.get(1).currency());
    }

    @Test
    void getAccountById_notFound_throwsAccountNotFoundException() throws NotFoundException {
        when(accountDao.findById(99L)).thenThrow(new NotFoundException("Not found"));

        assertThrows(AccountNotFoundException.class, () -> accountService.getAccountById(99L, 1L));
    }

    @Test
    void getAccountByNumber_ownerMatches_returnsAccountResponse() throws UserNotFoundException, NotFoundException, BadRequestException {
        String iban = "FC1207771234567812345678";
        var acc = buildAccount(10L, 1L, iban, Account.Currency.EUR, new BigDecimal("75.00"), Account.Status.ACTIVE);

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findByAccountNumber(iban)).thenReturn(acc);

        AccountDto.AccountResponse response = accountService.getAccountByNumber(iban, 1L);

        assertEquals(iban, response.accountNumber());
        assertEquals(new BigDecimal("75.00"), response.balance());
    }

    @Test
    void getAccountByNumber_differentOwner_throwsBadRequestException() throws UserNotFoundException, NotFoundException {
        String iban = "FC1207771234567812345678";
        var acc = buildAccount(10L, 2L, iban, Account.Currency.EUR, new BigDecimal("75.00"), Account.Status.ACTIVE);

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findByAccountNumber(iban)).thenReturn(acc);

        assertThrows(BadRequestException.class, () -> accountService.getAccountByNumber(iban, 1L));
    }

    @Test
    void getAccountByNumber_nullNumber_throwsBadRequestException() {
        assertThrows(BadRequestException.class, () -> accountService.getAccountByNumber(null, 1L));
        verifyNoInteractions(userService, accountDao);
    }
}