package com.fincarebackend.beneficiaries;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import com.fincarebackend.UserNotFoundException;
import com.fincarebackend.accounts.Account;
import com.fincarebackend.accounts.AccountDao;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BeneficiaryServiceTest {

    @Mock
    private BeneficiaryDao beneficiaryDao;

    @Mock
    private AccountDao accountDao;

    @Mock
    private UserService userService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private BeneficiaryService beneficiaryService;

    private UserDto.UserResponse activeUser(Long id) {
        return new UserDto.UserResponse(id, "user" + id + "@fincare.com", "First", "Last", "CUSTOMER", "ACTIVE");
    }

    private UserDto.UserResponse suspendedUser(Long id) {
        return new UserDto.UserResponse(id, "user" + id + "@fincare.com", "First", "Last", "CUSTOMER", "SUSPENDED");
    }

    private Account activeAccount(Long id, Long userId, Account.Currency currency) {
        return new Account(id, userId, "FC12077712345678123456" + id, currency, new BigDecimal("100.00"), Account.Status.ACTIVE, Instant.now());
    }

    private Account frozenAccount(Long id, Long userId, Account.Currency currency) {
        return new Account(id, userId, "FC12077712345678123456" + id, currency, new BigDecimal("100.00"), Account.Status.FROZEN, Instant.now());
    }

    private Beneficiary buildBeneficiary(Long id, Long userId, Long beneficiaryAccountId, String nickname) {
        return new Beneficiary(id, userId, beneficiaryAccountId, nickname, Instant.now());
    }


    @Test
    void addBeneficiary_validRequest_savesAndReturnsResponse() throws Exception {
        var request = new BeneficiaryDto.CreateBeneficiaryRequest(20L, "Alex");
        var targetAccount = activeAccount(20L, 2L, Account.Currency.EUR);

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(userService.getUserById(2L)).thenReturn(activeUser(2L));
        when(accountDao.findById(20L)).thenReturn(targetAccount);
        when(beneficiaryDao.existsByUserIdAndAccountId(1L, 20L)).thenReturn(false);
        when(beneficiaryDao.createBeneficiary(any(Beneficiary.class))).thenAnswer(inv -> {
            Beneficiary arg = inv.getArgument(0);
            return new Beneficiary(50L, arg.userId(), arg.recipientId(), arg.nickname(), Instant.now());
        });

        BeneficiaryDto.BeneficiaryResponse response = beneficiaryService.addBeneficiary(request, 1L);

        ArgumentCaptor<Beneficiary> captor = ArgumentCaptor.forClass(Beneficiary.class);
        verify(beneficiaryDao).createBeneficiary(captor.capture());
        Beneficiary savedArg = captor.getValue();

        assertNull(savedArg.id());
        assertEquals(1L, savedArg.userId());
        assertEquals(20L, savedArg.recipientId());
        assertEquals("Alex", savedArg.nickname());

        assertEquals(50L, response.id());
        assertEquals(20L, response.targetAccountId());
        assertEquals("Alex", response.nickname());
        assertEquals("EUR", response.currency());
        verify(auditService).log(1L, AuditAction.BENEFICIARY_ADDED, AuditEntityType.BENEFICIARY, 50L, "Added beneficiary Alex");
    }

    @Test
    void addBeneficiary_nullRequest_throwsBadRequestException() {
        assertThrows(BadRequestException.class, () -> beneficiaryService.addBeneficiary(null, 1L));
        verifyNoInteractions(userService, accountDao, beneficiaryDao);
    }

    @Test
    void addBeneficiary_inactiveUser_throwsBadRequestException() throws Exception {
        var request = new BeneficiaryDto.CreateBeneficiaryRequest(20L, "Alex");
        when(userService.getUserById(1L)).thenReturn(suspendedUser(1L));

        assertThrows(UserNotFoundException.class, () -> beneficiaryService.addBeneficiary(request, 1L));
        verifyNoInteractions(accountDao, beneficiaryDao);
    }

    @Test
    void addBeneficiary_ownAccount_throwsBadRequestException() throws Exception {
        var request = new BeneficiaryDto.CreateBeneficiaryRequest(10L, "My Savings");
        var ownAccount = activeAccount(10L, 1L, Account.Currency.EUR);

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findById(10L)).thenReturn(ownAccount);

        assertThrows(BadRequestException.class, () -> beneficiaryService.addBeneficiary(request, 1L));
        verify(beneficiaryDao, never()).createBeneficiary(any());
    }

    @Test
    void addBeneficiary_frozenTargetAccount_throwsBadRequestException() throws Exception {
        var request = new BeneficiaryDto.CreateBeneficiaryRequest(20L, "Alex");
        var frozen = frozenAccount(20L, 2L, Account.Currency.EUR);

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(accountDao.findById(20L)).thenReturn(frozen);

        assertThrows(BadRequestException.class, () -> beneficiaryService.addBeneficiary(request, 1L));
        verify(beneficiaryDao, never()).createBeneficiary(any());
    }

    @Test
    void addBeneficiary_inactiveTargetUser_throwsBadRequestException() throws Exception {
        var request = new BeneficiaryDto.CreateBeneficiaryRequest(20L, "Alex");
        var targetAccount = activeAccount(20L, 2L, Account.Currency.EUR);

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(userService.getUserById(2L)).thenReturn(suspendedUser(2L));
        when(accountDao.findById(20L)).thenReturn(targetAccount);

        assertThrows(BadRequestException.class, () -> beneficiaryService.addBeneficiary(request, 1L));
        verify(beneficiaryDao, never()).createBeneficiary(any());
    }

    @Test
    void addBeneficiary_alreadyExists_throwsBadRequestException() throws Exception {
        var request = new BeneficiaryDto.CreateBeneficiaryRequest(20L, "Alex");
        var targetAccount = activeAccount(20L, 2L, Account.Currency.EUR);

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(userService.getUserById(2L)).thenReturn(activeUser(2L));
        when(accountDao.findById(20L)).thenReturn(targetAccount);
        when(beneficiaryDao.existsByUserIdAndAccountId(1L, 20L)).thenReturn(true);

        assertThrows(BadRequestException.class, () -> beneficiaryService.addBeneficiary(request, 1L));
        verify(beneficiaryDao, never()).createBeneficiary(any());
    }

    @Test
    void getUserBeneficiaries_validUser_returnsMappedBeneficiariesWithCurrency() throws Exception {
        var b1 = buildBeneficiary(1L, 1L, 20L, "Alex");
        var b2 = buildBeneficiary(2L, 1L, 30L, "Maria");

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(beneficiaryDao.findByUserId(1L)).thenReturn(List.of(b1, b2));
        when(accountDao.findById(20L)).thenReturn(activeAccount(20L, 2L, Account.Currency.EUR));
        when(accountDao.findById(30L)).thenReturn(activeAccount(30L, 3L, Account.Currency.USD));

        List<BeneficiaryDto.BeneficiaryResponse> responses = beneficiaryService.getUserBeneficiaries(1L);

        assertEquals(2, responses.size());
        assertEquals("Alex", responses.get(0).nickname());
        assertEquals("EUR", responses.get(0).currency());
        assertEquals("Maria", responses.get(1).nickname());
        assertEquals("USD", responses.get(1).currency());
    }

    @Test
    void getBeneficiaryById_ownerMatches_returnsResponse() throws Exception {
        var b1 = buildBeneficiary(1L, 1L, 20L, "Alex");

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(beneficiaryDao.findById(1L)).thenReturn(b1);
        when(accountDao.findById(20L)).thenReturn(activeAccount(20L, 2L, Account.Currency.UAH));

        BeneficiaryDto.BeneficiaryResponse response = beneficiaryService.getBeneficiaryById(1L, 1L);

        assertEquals(1L, response.id());
        assertEquals("Alex", response.nickname());
        assertEquals("UAH", response.currency());
    }

    @Test
    void getBeneficiaryById_differentOwner_throwsBadRequestException() throws Exception {
        var otherUserBeneficiary = buildBeneficiary(1L, 99L, 20L, "Alex");

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(beneficiaryDao.findById(1L)).thenReturn(otherUserBeneficiary);

        assertThrows(BadRequestException.class, () -> beneficiaryService.getBeneficiaryById(1L, 1L));
    }

    @Test
    void getBeneficiaryById_nullId_throwsBadRequestException() throws Exception {
        when(userService.getUserById(1L)).thenReturn(activeUser(1L));

        assertThrows(BadRequestException.class, () -> beneficiaryService.getBeneficiaryById(null, 1L));
        verifyNoInteractions(beneficiaryDao);
    }

    @Test
    void getBeneficiaryById_notFound_throwsNotFoundException() throws Exception {
        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(beneficiaryDao.findById(99L)).thenThrow(new NotFoundException("Beneficiary not found"));

        assertThrows(NotFoundException.class, () -> beneficiaryService.getBeneficiaryById(99L, 1L));
    }

    @Test
    void updateBeneficiary_validOwner_updatesNicknameAndReturnsResponse() throws Exception {
        var existing = buildBeneficiary(1L, 1L, 20L, "Old Nickname");
        var updated = buildBeneficiary(1L, 1L, 20L, "New Nickname");
        var request = new BeneficiaryDto.UpdateBeneficiaryRequest("New Nickname");

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(beneficiaryDao.findById(1L)).thenReturn(existing);
        when(beneficiaryDao.updateBeneficiaryNickname(any(Beneficiary.class))).thenReturn(updated);
        when(accountDao.findById(20L)).thenReturn(activeAccount(20L, 2L, Account.Currency.EUR));

        BeneficiaryDto.BeneficiaryResponse response = beneficiaryService.updateBeneficiary(1L, request, 1L);

        ArgumentCaptor<Beneficiary> captor = ArgumentCaptor.forClass(Beneficiary.class);
        verify(beneficiaryDao).updateBeneficiaryNickname(captor.capture());
        assertEquals(1L, captor.getValue().id());
        assertEquals("New Nickname", captor.getValue().nickname());
        assertEquals("New Nickname", response.nickname());
        verify(auditService).log(1L, AuditAction.BENEFICIARY_UPDATED, AuditEntityType.BENEFICIARY, 1L, "Updated beneficiary nickname to New Nickname");
    }

    @Test
    void updateBeneficiary_nullRequest_throwsBadRequestException() {
        assertThrows(BadRequestException.class, () -> beneficiaryService.updateBeneficiary(1L, null, 1L));
        verifyNoInteractions(userService, beneficiaryDao);
    }

    @Test
    void updateBeneficiary_differentOwner_throwsBadRequestException() throws Exception {
        var otherUserBeneficiary = buildBeneficiary(1L, 99L, 20L, "Alex");
        var request = new BeneficiaryDto.UpdateBeneficiaryRequest("Hacked");

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(beneficiaryDao.findById(1L)).thenReturn(otherUserBeneficiary);

        assertThrows(BadRequestException.class, () -> beneficiaryService.updateBeneficiary(1L, request, 1L));
        verify(beneficiaryDao, never()).updateBeneficiaryNickname(any());
    }

    @Test
    void deleteBeneficiary_validOwner_deletesBeneficiary() throws Exception {
        var existing = buildBeneficiary(1L, 1L, 20L, "Alex");

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(beneficiaryDao.findById(1L)).thenReturn(existing);

        beneficiaryService.deleteBeneficiary(1L, 1L);

        verify(beneficiaryDao).delete(1L);
        verify(auditService).log(1L, AuditAction.BENEFICIARY_DELETED, AuditEntityType.BENEFICIARY, 1L, "Deleted beneficiary Alex");
    }

    @Test
    void deleteBeneficiary_differentOwner_throwsBadRequestException() throws Exception {
        var otherUserBeneficiary = buildBeneficiary(1L, 99L, 20L, "Alex");

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(beneficiaryDao.findById(1L)).thenReturn(otherUserBeneficiary);

        assertThrows(BadRequestException.class, () -> beneficiaryService.deleteBeneficiary(1L, 1L));
        verify(beneficiaryDao, never()).delete(any());
    }
}