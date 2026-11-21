package com.fincarebackend.audits;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;

import java.util.List;

public interface AuditDao {

    Audit createAudit(Audit audit) throws BadRequestException, NotFoundException;

    Audit findById(Long id) throws NotFoundException;

    List<Audit> findAll(int limit, int offset) throws BadRequestException;

    List<Audit> findByUserId(Long userId, int limit, int offset) throws BadRequestException;

}
