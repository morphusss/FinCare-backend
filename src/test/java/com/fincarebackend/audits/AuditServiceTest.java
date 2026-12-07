package com.fincarebackend.audits;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import com.fincarebackend.UserNotFoundException;
import com.fincarebackend.users.UserDto;
import com.fincarebackend.users.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    private AuditDao auditDao;

    @Mock
    private UserService userService;

    @InjectMocks
    private AuditService auditService;

    private UserDto.UserResponse activeUser(Long id) {
        return new UserDto.UserResponse(id, "user" + id + "@fincare.com", "First", "Last", "CUSTOMER", "ACTIVE");
    }

    private Audit buildAudit(Long id, Long userId, String action, String entityType, Long entityId, String description) {
        return new Audit(id, userId, action, entityType, entityId, description, Instant.now());
    }

    @Test
    void log_validInputs_createsAuditWithEnumNames() throws Exception {
        auditService.log(1L, AuditAction.TRANSFER_COMPLETED, AuditEntityType.TRANSFER, 42L, "Transferred 100.00 EUR");

        ArgumentCaptor<Audit> captor = ArgumentCaptor.forClass(Audit.class);
        verify(auditDao).createAudit(captor.capture());
        Audit saved = captor.getValue();

        assertNull(saved.id());
        assertEquals(1L, saved.userId());
        assertEquals("TRANSFER_COMPLETED", saved.action());
        assertEquals("TRANSFER", saved.entityType());
        assertEquals(42L, saved.entityId());
        assertEquals("Transferred 100.00 EUR", saved.description());
    }

    @Test
    void log_nullUserIdForSystemEvent_createsAuditSuccessfully() throws Exception {
        auditService.log(null, AuditAction.USER_LOGIN_FAILED, AuditEntityType.USER, 5L, "Invalid password");

        ArgumentCaptor<Audit> captor = ArgumentCaptor.forClass(Audit.class);
        verify(auditDao).createAudit(captor.capture());
        assertNull(captor.getValue().userId());
        assertEquals("USER_LOGIN_FAILED", captor.getValue().action());
    }

    @Test
    void log_nullAction_throwsBadRequestException() {
        assertThrows(BadRequestException.class,
                () -> auditService.log(1L, null, AuditEntityType.ACCOUNT, 10L, "Desc"));
        verifyNoInteractions(auditDao);
    }

    @Test
    void log_nullEntityType_throwsBadRequestException() {
        assertThrows(BadRequestException.class,
                () -> auditService.log(1L, AuditAction.ACCOUNT_CREATED, null, 10L, "Desc"));
        verifyNoInteractions(auditDao);
    }

    @Test
    void log_invalidEntityId_throwsBadRequestException() {
        assertThrows(BadRequestException.class,
                () -> auditService.log(1L, AuditAction.ACCOUNT_CREATED, AuditEntityType.ACCOUNT, null, "Desc"));
        assertThrows(BadRequestException.class,
                () -> auditService.log(1L, AuditAction.ACCOUNT_CREATED, AuditEntityType.ACCOUNT, 0L, "Desc"));
        verifyNoInteractions(auditDao);
    }

    @Test
    void getAllAudits_validPageAndSize_returnsMappedAudits() throws Exception {
        var a1 = buildAudit(1L, 1L, "USER_REGISTERED", "USER", 1L, "Registered");
        var a2 = buildAudit(2L, 1L, "ACCOUNT_CREATED", "ACCOUNT", 10L, "Created EUR account");

        when(auditDao.findAll(20, 40)).thenReturn(List.of(a1, a2));

        List<AuditDto.AuditResponse> results = auditService.getAllAudits(2, 20);

        assertEquals(2, results.size());
        assertEquals(1L, results.get(0).id());
        assertEquals("USER_REGISTERED", results.get(0).action());
        assertEquals("ACCOUNT_CREATED", results.get(1).action());
        verify(auditDao).findAll(20, 40);
    }

    @Test
    void getAllAudits_invalidPageOrSize_throwsBadRequestException() {
        assertThrows(BadRequestException.class, () -> auditService.getAllAudits(-1, 20));
        assertThrows(BadRequestException.class, () -> auditService.getAllAudits(0, 0));
        assertThrows(BadRequestException.class, () -> auditService.getAllAudits(0, 101));
        verifyNoInteractions(auditDao);
    }

    @Test
    void getAuditsByUserId_validUserAndPagination_returnsMappedAudits() throws Exception {
        var a1 = buildAudit(5L, 1L, "DEPOSIT_COMPLETED", "TRANSFER", 99L, "Deposited 50.00 EUR");

        when(userService.getUserById(1L)).thenReturn(activeUser(1L));
        when(auditDao.findByUserId(1L, 10, 0)).thenReturn(List.of(a1));

        List<AuditDto.AuditResponse> results = auditService.getAuditsByUserId(1L, 0, 10);

        assertEquals(1, results.size());
        assertEquals(5L, results.get(0).id());
        assertEquals("DEPOSIT_COMPLETED", results.get(0).action());
        verify(auditDao).findByUserId(1L, 10, 0);
    }

    @Test
    void getAuditsByUserId_userNotFound_throwsUserNotFoundException() throws Exception {
        when(userService.getUserById(99L)).thenThrow(new UserNotFoundException("User not found"));

        assertThrows(UserNotFoundException.class, () -> auditService.getAuditsByUserId(99L, 0, 10));
        verifyNoInteractions(auditDao);
    }

    @Test
    void getAuditsByUserId_invalidPageOrSize_throwsBadRequestException() throws Exception {
        assertThrows(BadRequestException.class, () -> auditService.getAuditsByUserId(1L, -1, 10));
        assertThrows(BadRequestException.class, () -> auditService.getAuditsByUserId(1L, 0, 0));
        assertThrows(BadRequestException.class, () -> auditService.getAuditsByUserId(1L, 0, 150));
        verifyNoInteractions(auditDao);
    }

    @Test
    void getAuditById_existingId_returnsAuditResponse() throws Exception {
        var audit = buildAudit(10L, 1L, "ACCOUNT_FROZEN", "ACCOUNT", 3L, "Frozen by admin");
        when(auditDao.findById(10L)).thenReturn(audit);

        AuditDto.AuditResponse response = auditService.getAuditById(10L);

        assertEquals(10L, response.id());
        assertEquals(1L, response.userId());
        assertEquals("ACCOUNT_FROZEN", response.action());
        assertEquals("ACCOUNT", response.entityType());
        assertEquals(3L, response.entityId());
        assertEquals("Frozen by admin", response.description());
    }

    @Test
    void getAuditById_nullId_throwsBadRequestException() {
        assertThrows(BadRequestException.class, () -> auditService.getAuditById(null));
        verifyNoInteractions(auditDao);
    }

    @Test
    void getAuditById_notFound_throwsNotFoundException() throws Exception {
        when(auditDao.findById(404L)).thenThrow(new NotFoundException("Audit not found"));

        assertThrows(NotFoundException.class, () -> auditService.getAuditById(404L));
    }
}