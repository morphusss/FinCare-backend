package com.fincarebackend.audits;

import com.TestFactory;
import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public abstract class AuditDaoTest {

    protected AuditDao auditDao;
    protected Long testUserId;
    protected Long secondUserId;

    protected String uniqueDescription() {
        return "AUDIT-" + TestFactory.uniqueSuffix();
    }

    protected Audit audit(String description) {
        return new Audit(
                null,
                testUserId,
                "TRANSFER_CREATED",
                "TRANSFER",
                100L,
                description
        );
    }

    protected Audit audit(Long userId, String action, String entityType, Long entityId, String description) {
        return new Audit(
                null,
                userId,
                action,
                entityType,
                entityId,
                description
        );
    }

    @Test
    void createAuditValidAuditSavesAndGeneratesId() throws BadRequestException {
        String description = uniqueDescription();
        var newAudit = audit(description);

        var created = auditDao.createAudit(newAudit);

        assertNotNull(created);
        assertNotNull(created.id());
        assertTrue(created.id() > 0);
        assertEquals(testUserId, created.userId());
        assertEquals(description, created.description());
    }

    @Test
    void createAuditSystemEventWithNullUserIdSavesAndReadsNullUserId() throws BadRequestException, NotFoundException {
        String description = uniqueDescription();
        var systemAudit = audit(null, "SYSTEM_CLEANUP", "ACCOUNT", 42L, description);

        var created = auditDao.createAudit(systemAudit);
        var reloaded = auditDao.findById(created.id());

        assertNotNull(created.id());
        assertNull(created.userId());
        assertNull(reloaded.userId());
        assertEquals("SYSTEM_CLEANUP", reloaded.action());
        assertEquals("ACCOUNT", reloaded.entityType());
        assertEquals(42L, reloaded.entityId());
        assertEquals(description, reloaded.description());
    }

    @Test
    void createAuditNullAuditThrowsBadRequestException() {
        assertThrows(BadRequestException.class, () -> auditDao.createAudit(null));
    }

    @Test
    void findByIdExistingAuditReturnsAllPersistedFields() throws BadRequestException, NotFoundException {
        String description = uniqueDescription();
        var toCreate = audit(testUserId, "ACCOUNT_FROZEN", "ACCOUNT", 77L, description);
        var created = auditDao.createAudit(toCreate);

        var found = auditDao.findById(created.id());

        assertEquals(created.id(), found.id());
        assertEquals(testUserId, found.userId());
        assertEquals("ACCOUNT_FROZEN", found.action());
        assertEquals("ACCOUNT", found.entityType());
        assertEquals(77L, found.entityId());
        assertEquals(description, found.description());
        assertNotNull(found.createdAt());
    }

    @Test
    void findByIdMissingAuditThrowsNotFoundException() {
        Long nonExistentId = 999_999_999L;

        assertThrows(NotFoundException.class, () -> auditDao.findById(nonExistentId));
    }

    @Test
    void findAllRespectsPaginationAndOrdersNewestFirst() throws BadRequestException {
        var first = auditDao.createAudit(audit(uniqueDescription()));
        var second = auditDao.createAudit(audit(uniqueDescription()));
        var third = auditDao.createAudit(audit(uniqueDescription()));

        List<Audit> firstPage = auditDao.findAll(2, 0);
        List<Audit> secondPage = auditDao.findAll(2, 2);

        assertEquals(2, firstPage.size());
        assertEquals(third.id(), firstPage.get(0).id());
        assertEquals(second.id(), firstPage.get(1).id());
        assertTrue(secondPage.stream().anyMatch(a -> a.id().equals(first.id())));
    }

    @Test
    void findByUserIdReturnsOnlyMatchingUserLogsWithPagination() throws BadRequestException {
        var userFirst = auditDao.createAudit(audit(testUserId, "LOGIN", "USER", testUserId, uniqueDescription()));
        auditDao.createAudit(audit(secondUserId, "LOGIN", "USER", secondUserId, uniqueDescription()));
        var userSecond = auditDao.createAudit(audit(testUserId, "LOGOUT", "USER", testUserId, uniqueDescription()));

        List<Audit> allForUser = auditDao.findByUserId(testUserId, 10, 0);
        List<Audit> pagedForUser = auditDao.findByUserId(testUserId, 1, 1);

        assertEquals(2, allForUser.size());
        assertEquals(userSecond.id(), allForUser.get(0).id());
        assertEquals(userFirst.id(), allForUser.get(1).id());

        assertEquals(1, pagedForUser.size());
        assertEquals(userFirst.id(), pagedForUser.get(0).id());
    }

    @Test
    void findByUserIdUserWithoutLogsReturnsEmptyList() throws BadRequestException {
        Long userWithoutLogs = 999_999_999L;

        List<Audit> found = auditDao.findByUserId(userWithoutLogs, 10, 0);

        assertTrue(found.isEmpty());
    }

    @Test
    void findAllNegativeLimitOrOffsetThrowsBadRequestException() {
        assertThrows(BadRequestException.class, () -> auditDao.findAll(-1, 0));
        assertThrows(BadRequestException.class, () -> auditDao.findAll(10, -1));
    }

    @Test
    void findByUserIdNegativeLimitOrOffsetThrowsBadRequestException() {
        assertThrows(BadRequestException.class, () -> auditDao.findByUserId(testUserId, -1, 0));
        assertThrows(BadRequestException.class, () -> auditDao.findByUserId(testUserId, 10, -1));
    }
}
