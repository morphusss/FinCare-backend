package com.fincarebackend.audits;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import com.fincarebackend.UserNotFoundException;
import com.fincarebackend.users.UserService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class AuditService {

    private final AuditDao auditDao;

    private final UserService userService;

    public AuditService(AuditDao auditDao, UserService userService) {
        this.auditDao = auditDao;
        this.userService = userService;
    }

    public void log(Long userId, AuditAction action,
                    AuditEntityType entityType, Long entityId, String description)
            throws BadRequestException {
        if (action == null) {
            throw new BadRequestException("Audit action is required");
        }
        if (entityType == null) {
            throw new BadRequestException("Audit entity type is required");
        }
        if (entityId == null || entityId <= 0L) {
            throw new BadRequestException("Valid entity ID is required");
        }

        var audit = new Audit(
                null,
                userId,
                action.name(),
                entityType.name(),
                entityId,
                description
        );
        auditDao.createAudit(audit);
    }

    public List<AuditDto.AuditResponse> getAllAudits(int page, int size) throws BadRequestException {
        if (!validatePageAndSize(page, size))
            throw new BadRequestException("Invalid page or size");

        var offset = page * size;
        return auditDao.findAll(size, offset).stream()
                .map(this::toAuditResponse)
                .collect(Collectors.toList());
    }

    public List<AuditDto.AuditResponse> getAuditsByUserId(Long userId, int page, int size)
            throws BadRequestException, UserNotFoundException {
        if (!validatePageAndSize(page, size))
            throw new BadRequestException("Invalid page or size");

        userService.getUserById(userId);

        var offset = page * size;
        return auditDao.findByUserId(userId, size, offset).stream()
                .map(this::toAuditResponse)
                .collect(Collectors.toList());
    }

    public AuditDto.AuditResponse getAuditById(Long auditId) throws BadRequestException, NotFoundException {
        if (auditId == null)
            throw new BadRequestException("Invalid audit id");

        return toAuditResponse(auditDao.findById(auditId));
    }

    private boolean validatePageAndSize(int page, int size) throws BadRequestException {
        return page >= 0 && size > 0 && size <= 100;
    }

    private AuditDto.AuditResponse toAuditResponse(Audit audit) {
        return new AuditDto.AuditResponse(
                audit.id(),
                audit.userId(),
                audit.action(),
                audit.entityType(),
                audit.entityId(),
                audit.description(),
                audit.createdAt()
        );
    }
}
