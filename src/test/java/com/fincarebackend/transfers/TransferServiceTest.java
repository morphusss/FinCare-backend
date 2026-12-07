package com.fincarebackend.transfers;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import com.fincarebackend.WrongBalanceException;
import com.fincarebackend.accounts.Account;
import com.fincarebackend.accounts.AccountDao;
import com.fincarebackend.audits.AuditAction;
import com.fincarebackend.audits.AuditEntityType;
import com.fincarebackend.audits.AuditService;
import com.fincarebackend.transfers.exchange.ExchangeRateService;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private TransferDao transferDao;

    @Mock
    private AccountDao accountDao;

    @Mock
    private UserService userService;

    @Mock
    private ExchangeRateService exchangeRateService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private TransferService transferService;

    private UserDto.UserResponse activeUser(Long id) {
        return new UserDto.UserResponse(id, "user" + id + "@fincare.com", "First", "Last", "CUSTOMER", "ACTIVE");
    }

    private UserDto.UserResponse suspendedUser(Long id) {
        return new UserDto.UserResponse(id, "user" + id + "@fincare.com", "First", "Last", "CUSTOMER", "SUSPENDED");
    }

    private Account activeAccount(Long id, Long userId, Account.Currency currency, BigDecimal balance) {
        return new Account(id, userId, "FC12077712345678123456" + id, currency, balance, Account.Status.ACTIVE, Instant.now());
    }

    private Account frozenAccount(Long id, Long userId, Account.Currency currency, BigDecimal balance) {
        return new Account(id, userId, "FC12077712345678123456" + id, currency, balance, Account.Status.FROZEN, Instant.now());
    }


    @Test
    void transfer_validCrossCurrencyTransfer_updatesBalancesAndSavesTransfer() throws Exception {
        var request = new TransferDto.TransferRequest(10L, 20L, new BigDecimal("100.00"), "Rent");
        var sender = activeAccount(10L, 1L, Account.Currency.EUR, new BigDecimal("250.00"));
        var recipient = activeAccount(20L, 2L, Account.Currency.USD, new BigDecimal("50.00"));
        var conversion = new ExchangeRateService.ConversionResult(new BigDecimal("1.080000"), new BigDecimal("108.00"));

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(userService.getUserById(2L)).thenReturn(activeUser(2L));
        when(accountDao.findById(10L)).thenReturn(sender);
        when(accountDao.findById(20L)).thenReturn(recipient);
        when(exchangeRateService.convert(new BigDecimal("100.00"), Account.Currency.EUR, Account.Currency.USD))
                .thenReturn(conversion);
        when(transferDao.createTransfer(any(Transfer.class))).thenAnswer(inv -> {
            Transfer arg = inv.getArgument(0);
            return new Transfer(
                    99L, arg.type(), arg.senderAccountId(), arg.recipientAccountId(),
                    arg.sourceAmount(), arg.destinationAmount(), arg.exchangeRate(),
                    arg.status(), arg.failureMessage(), arg.referenceMessage(), Instant.now()
            );
        });

        TransferDto.TransferResponse response = transferService.transfer(request, 1L);

        verify(accountDao).changeBalance(10L, new BigDecimal("-100.00"));
        verify(accountDao).changeBalance(20L, new BigDecimal("108.00"));

        ArgumentCaptor<Transfer> captor = ArgumentCaptor.forClass(Transfer.class);
        verify(transferDao).createTransfer(captor.capture());
        Transfer savedArg = captor.getValue();
        assertEquals(Transfer.Type.TRANSFER, savedArg.type());
        assertEquals(Transfer.Status.COMPLETED, savedArg.status());
        assertEquals(new BigDecimal("100.00"), savedArg.sourceAmount());
        assertEquals(new BigDecimal("108.00"), savedArg.destinationAmount());

        assertEquals(99L, response.id());
        assertEquals("TRANSFER", response.type());
        assertEquals("COMPLETED", response.status());
        assertEquals("Rent", response.referenceMessage());
        verify(auditService).log(1L, AuditAction.TRANSFER_COMPLETED, AuditEntityType.TRANSFER, 99L,
                "Transferred 100.00 EUR to account 20");
    }

    @Test
    void transfer_nullRequest_throwsBadRequestException() {
        assertThrows(BadRequestException.class, () -> transferService.transfer(null, 1L));
        verifyNoInteractions(userService, accountDao, transferDao);
    }

    @Test
    void transfer_inactiveSenderUser_throwsBadRequestException() throws Exception {
        var request = new TransferDto.TransferRequest(10L, 20L, new BigDecimal("50.00"), "Test");
        when(userService.getUserById(1L)).thenReturn(suspendedUser(1L));

        assertThrows(BadRequestException.class, () -> transferService.transfer(request, 1L));
        verifyNoInteractions(accountDao, transferDao);
    }

    @Test
    void transfer_senderDoesNotOwnAccount_throwsBadRequestException() throws Exception {
        var request = new TransferDto.TransferRequest(10L, 20L, new BigDecimal("50.00"), "Test");
        var otherUsersAccount = activeAccount(10L, 99L, Account.Currency.EUR, new BigDecimal("200.00"));

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findById(10L)).thenReturn(otherUsersAccount);

        assertThrows(BadRequestException.class, () -> transferService.transfer(request, 1L));
        verify(accountDao, never()).changeBalance(any(), any());
    }

    @Test
    void transfer_frozenSenderAccount_throwsBadRequestException() throws Exception {
        var request = new TransferDto.TransferRequest(10L, 20L, new BigDecimal("50.00"), "Test");
        var frozenSender = frozenAccount(10L, 1L, Account.Currency.EUR, new BigDecimal("200.00"));

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findById(10L)).thenReturn(frozenSender);

        assertThrows(BadRequestException.class, () -> transferService.transfer(request, 1L));
        verify(accountDao, never()).changeBalance(any(), any());
    }

    @Test
    void transfer_sameSenderAndRecipientAccount_throwsBadRequestException() throws Exception {
        var request = new TransferDto.TransferRequest(10L, 10L, new BigDecimal("50.00"), "Self");
        var sender = activeAccount(10L, 1L, Account.Currency.EUR, new BigDecimal("200.00"));

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findById(10L)).thenReturn(sender);

        assertThrows(BadRequestException.class, () -> transferService.transfer(request, 1L));
        verify(accountDao, never()).changeBalance(any(), any());
    }

    @Test
    void transfer_frozenRecipientAccount_throwsBadRequestException() throws Exception {
        var request = new TransferDto.TransferRequest(10L, 20L, new BigDecimal("50.00"), "Test");
        var sender = activeAccount(10L, 1L, Account.Currency.EUR, new BigDecimal("200.00"));
        var frozenRecipient = frozenAccount(20L, 2L, Account.Currency.EUR, new BigDecimal("50.00"));

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findById(10L)).thenReturn(sender);
        when(accountDao.findById(20L)).thenReturn(frozenRecipient);

        assertThrows(BadRequestException.class, () -> transferService.transfer(request, 1L));
        verify(accountDao, never()).changeBalance(any(), any());
    }

    @Test
    void transfer_inactiveRecipientUser_throwsBadRequestException() throws Exception {
        var request = new TransferDto.TransferRequest(10L, 20L, new BigDecimal("50.00"), "Test");
        var sender = activeAccount(10L, 1L, Account.Currency.EUR, new BigDecimal("200.00"));
        var recipient = activeAccount(20L, 2L, Account.Currency.EUR, new BigDecimal("50.00"));

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(userService.getUserById(2L)).thenReturn(suspendedUser(2L));
        when(accountDao.findById(10L)).thenReturn(sender);
        when(accountDao.findById(20L)).thenReturn(recipient);

        assertThrows(BadRequestException.class, () -> transferService.transfer(request, 1L));
        verify(accountDao, never()).changeBalance(any(), any());
    }

    @Test
    void transfer_insufficientBalance_throwsWrongBalanceException() throws Exception {
        var request = new TransferDto.TransferRequest(10L, 20L, new BigDecimal("300.00"), "Too much");
        var sender = activeAccount(10L, 1L, Account.Currency.EUR, new BigDecimal("200.00"));
        var recipient = activeAccount(20L, 2L, Account.Currency.EUR, new BigDecimal("50.00"));

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(userService.getUserById(2L)).thenReturn(activeUser(2L));
        when(accountDao.findById(10L)).thenReturn(sender);
        when(accountDao.findById(20L)).thenReturn(recipient);

        assertThrows(WrongBalanceException.class, () -> transferService.transfer(request, 1L));
        verify(accountDao, never()).changeBalance(any(), any());
        verify(transferDao, never()).createTransfer(any());
    }

    @Test
    void deposit_validActiveUserAndAccount_creditsBalanceAndSavesDeposit() throws Exception {
        var request = new TransferDto.DepositRequest(10L, new BigDecimal("125.50"));
        var account = activeAccount(10L, 1L, Account.Currency.EUR, new BigDecimal("100.00"));

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findById(10L)).thenReturn(account);
        when(transferDao.createTransfer(any(Transfer.class))).thenAnswer(inv -> {
            Transfer arg = inv.getArgument(0);
            return new Transfer(
                    55L, arg.type(), arg.senderAccountId(), arg.recipientAccountId(),
                    arg.sourceAmount(), arg.destinationAmount(), arg.exchangeRate(),
                    arg.status(), arg.failureMessage(), arg.referenceMessage(), Instant.now()
            );
        });

        TransferDto.TransferResponse response = transferService.deposit(request, 1L, 1L);

        verify(accountDao).changeBalance(10L, new BigDecimal("125.50"));
        assertEquals(55L, response.id());
        assertEquals("DEPOSIT", response.type());
        assertEquals(1L, response.senderAccountId());
        assertEquals(10L, response.recipientAccountId());
        assertEquals(new BigDecimal("125.50"), response.destinationAmount());
        assertEquals("COMPLETED", response.status());
        verify(auditService).log(1L, AuditAction.DEPOSIT_COMPLETED, AuditEntityType.TRANSFER, 55L,
                "Deposited 125.50 EUR");
    }

    @Test
    void deposit_nullRequest_throwsBadRequestException() {
        assertThrows(BadRequestException.class, () -> transferService.deposit(null, 1L, 1L));
        verifyNoInteractions(userService, accountDao, transferDao);
    }

    @Test
    void deposit_frozenAccount_throwsBadRequestException() throws Exception {
        var request = new TransferDto.DepositRequest(10L, new BigDecimal("50.00"));
        var frozen = frozenAccount(10L, 1L, Account.Currency.EUR, new BigDecimal("100.00"));

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findById(10L)).thenReturn(frozen);

        assertThrows(BadRequestException.class, () -> transferService.deposit(request, 1L, 1L));
        verify(accountDao, never()).changeBalance(any(), any());
    }

    @Test
    void deposit_differentOwner_throwsBadRequestException() throws Exception {
        var request = new TransferDto.DepositRequest(10L, new BigDecimal("50.00"));
        var otherAccount = activeAccount(10L, 2L, Account.Currency.EUR, new BigDecimal("100.00"));

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findById(10L)).thenReturn(otherAccount);

        assertThrows(BadRequestException.class, () -> transferService.deposit(request, 1L, 1L));
        verify(accountDao, never()).changeBalance(any(), any());
    }

    @Test
    void getAllByAccountId_ownerMatches_returnsMappedTransfers() throws Exception {
        var account = activeAccount(10L, 1L, Account.Currency.EUR, new BigDecimal("100.00"));
        var t1 = new Transfer(1L, Transfer.Type.DEPOSIT, 1L, 10L, new BigDecimal("100.00"), new BigDecimal("100.00"), BigDecimal.ONE, Transfer.Status.COMPLETED, null, "Deposit", Instant.now());
        var t2 = new Transfer(2L, Transfer.Type.TRANSFER, 10L, 20L, new BigDecimal("25.00"), new BigDecimal("25.00"), BigDecimal.ONE, Transfer.Status.COMPLETED, null, "Coffee", Instant.now());

        when(accountDao.findById(10L)).thenReturn(account);
        when(transferDao.findByAccountId(10L)).thenReturn(List.of(t1, t2));

        List<TransferDto.TransferResponse> results = transferService.getAllByAccountId(10L, 1L);

        assertEquals(2, results.size());
        assertEquals("DEPOSIT", results.get(0).type());
        assertEquals("TRANSFER", results.get(1).type());
    }

    @Test
    void getAllByAccountId_differentOwner_throwsBadRequestException() throws Exception {
        var otherAccount = activeAccount(10L, 2L, Account.Currency.EUR, new BigDecimal("100.00"));
        when(accountDao.findById(10L)).thenReturn(otherAccount);

        assertThrows(BadRequestException.class, () -> transferService.getAllByAccountId(10L, 1L));
        verify(transferDao, never()).findByAccountId(any());
    }

    @Test
    void getTransfersBetweenAccounts_validAccounts_returnsChatHistory() throws Exception {
        var myAccount = activeAccount(10L, 1L, Account.Currency.EUR, new BigDecimal("100.00"));
        var otherAccount = activeAccount(20L, 2L, Account.Currency.EUR, new BigDecimal("50.00"));
        var t1 = new Transfer(1L, Transfer.Type.TRANSFER, 10L, 20L, new BigDecimal("15.00"), new BigDecimal("15.00"), BigDecimal.ONE, Transfer.Status.COMPLETED, null, "Lunch", Instant.now());

        when(accountDao.findById(10L)).thenReturn(myAccount);
        when(accountDao.findById(20L)).thenReturn(otherAccount);
        when(transferDao.findBetweenAccounts(10L, 20L)).thenReturn(List.of(t1));

        List<TransferDto.TransferResponse> results = transferService.getTransfersBetweenAccounts(10L, 20L, 1L);

        assertEquals(1, results.size());
        assertEquals("Lunch", results.get(0).referenceMessage());
    }

    @Test
    void getTransfersBetweenAccounts_nullOtherAccountId_throwsBadRequestException() throws Exception {
        var myAccount = activeAccount(10L, 1L, Account.Currency.EUR, new BigDecimal("100.00"));
        when(accountDao.findById(10L)).thenReturn(myAccount);

        assertThrows(BadRequestException.class, () -> transferService.getTransfersBetweenAccounts(10L, null, 1L));
        verify(transferDao, never()).findBetweenAccounts(any(), any());
    }

    @Test
    void getTransfersBetweenAccounts_otherAccountNotFound_throwsNotFoundException() throws Exception {
        var myAccount = activeAccount(10L, 1L, Account.Currency.EUR, new BigDecimal("100.00"));
        when(accountDao.findById(10L)).thenReturn(myAccount);
        when(accountDao.findById(99L)).thenThrow(new NotFoundException("Account not found"));

        assertThrows(NotFoundException.class, () -> transferService.getTransfersBetweenAccounts(10L, 99L, 1L));
        verify(transferDao, never()).findBetweenAccounts(any(), any());
    }

    @Test
    void getAllTransfers_returnsAllMappedTransfers() {
        var t1 = new Transfer(1L, Transfer.Type.TRANSFER, 10L, 20L, new BigDecimal("40.00"), new BigDecimal("40.00"), BigDecimal.ONE, Transfer.Status.COMPLETED, null, "Invoice", Instant.now());
        when(transferDao.findAll()).thenReturn(List.of(t1));

        List<TransferDto.TransferResponse> results = transferService.getAllTransfers();

        assertEquals(1, results.size());
        assertEquals(1L, results.get(0).id());
    }
}