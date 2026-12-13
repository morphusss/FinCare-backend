package com.fincarebackend.beneficiaries;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import com.fincarebackend.UserNotFoundException;
import com.fincarebackend.accounts.Account;
import com.fincarebackend.accounts.AccountDao;
import com.fincarebackend.audits.AuditAction;
import com.fincarebackend.audits.AuditEntityType;
import com.fincarebackend.audits.AuditService;
import com.fincarebackend.users.User;
import com.fincarebackend.users.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BeneficiaryService {

    private final BeneficiaryDao beneficiaryDao;

    private final UserService userService;

    private final AccountDao accountDao;

    private final AuditService auditService;

    public BeneficiaryService(BeneficiaryDao beneficiaryDao, UserService userService, AccountDao accountDao, AuditService auditService) {
        this.beneficiaryDao = beneficiaryDao;
        this.userService = userService;
        this.accountDao = accountDao;
        this.auditService = auditService;
    }

    @Transactional(rollbackFor = Exception.class)
    public BeneficiaryDto.BeneficiaryResponse addBeneficiary(
            BeneficiaryDto.CreateBeneficiaryRequest request, Long userId)
            throws BadRequestException, UserNotFoundException, NotFoundException {
        if (request == null)
            throw new BadRequestException("Request is required");

        var user = userService.getUserById(userId);
        if (!User.Status.ACTIVE.name().equals(user.status()))
            throw new UserNotFoundException("User must be active");

        var targetAccount = accountDao.findByAccountNumber(request.accountNumber());
        if (targetAccount.userId().equals(userId))
            throw new BadRequestException("Beneficiary account must be the different from the user account");

        if (targetAccount.status() != Account.Status.ACTIVE) {
            throw new BadRequestException("Beneficiary account is not active");
        }

        var targetUser = userService.getUserById(targetAccount.userId());
        if (!User.Status.ACTIVE.name().equals(targetUser.status())) {
            throw new BadRequestException("Beneficiary user is not active");
        }

        if (beneficiaryDao.existsByUserIdAndAccountId(userId, targetAccount.id())) {
            throw new BadRequestException("This account is already saved in your beneficiaries");
        }

        var beneficiary = new Beneficiary(
                null,
                userId,
                targetAccount.id(),
                request.nickname()
        );

        var saved = beneficiaryDao.createBeneficiary(beneficiary);
        auditService.log(userId, AuditAction.BENEFICIARY_ADDED, AuditEntityType.BENEFICIARY,
                saved.id(), "Added beneficiary " + saved.nickname());
        return toBeneficiaryResponse(saved, targetAccount);
    }

    public List<BeneficiaryDto.BeneficiaryResponse> getUserBeneficiaries(Long userId) throws UserNotFoundException {
        userService.getUserById(userId);

        return beneficiaryDao.findByUserId(userId).stream()
                .map(this::toBeneficiaryResponse)
                .toList();
    }

    public BeneficiaryDto.BeneficiaryResponse getBeneficiaryById(Long beneficiaryId, Long userId)
            throws NotFoundException, BadRequestException, UserNotFoundException {
        userService.getUserById(userId);
        var beneficiary = findOwnedBeneficiary(beneficiaryId, userId);
        return toBeneficiaryResponse(beneficiary);
    }

    @Transactional(rollbackFor = Exception.class)
    public BeneficiaryDto.BeneficiaryResponse updateBeneficiary(
            Long beneficiaryId,
            BeneficiaryDto.UpdateBeneficiaryRequest request,
            Long userId
    ) throws NotFoundException, BadRequestException, UserNotFoundException {
        if (request == null) {
            throw new BadRequestException("Update request cannot be null");
        }

        userService.getUserById(userId);
        var existing = findOwnedBeneficiary(beneficiaryId, userId);

        var toUpdate = new Beneficiary(
                existing.id(),
                existing.userId(),
                existing.recipientId(),
                request.nickname(),
                existing.createdAt()
        );

        var updated = beneficiaryDao.updateBeneficiaryNickname(toUpdate);
        auditService.log(userId, AuditAction.BENEFICIARY_UPDATED, AuditEntityType.BENEFICIARY,
                updated.id(), "Updated beneficiary nickname to " + updated.nickname());
        return toBeneficiaryResponse(updated);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteBeneficiary(Long beneficiaryId, Long userId)
            throws NotFoundException, BadRequestException, UserNotFoundException {
        userService.getUserById(userId);
        var existing = findOwnedBeneficiary(beneficiaryId, userId);
        beneficiaryDao.delete(existing.id());
        auditService.log(userId, AuditAction.BENEFICIARY_DELETED, AuditEntityType.BENEFICIARY,
                existing.id(), "Deleted beneficiary " + existing.nickname());
    }

    private Beneficiary findOwnedBeneficiary(Long beneficiaryId, Long userId)
            throws NotFoundException, BadRequestException {
        if (beneficiaryId == null) {
            throw new BadRequestException("Beneficiary ID is required");
        }

        var beneficiary = beneficiaryDao.findById(beneficiaryId);
        if (!beneficiary.userId().equals(userId)) {
            throw new BadRequestException("Beneficiary does not belong to this user");
        }

        return beneficiary;
    }

    private BeneficiaryDto.BeneficiaryResponse toBeneficiaryResponse(Beneficiary beneficiary) {
        String currency;
        try {
            currency = String.valueOf(accountDao.findById(beneficiary.recipientId()).currency());
        } catch (NotFoundException e) {
            currency = null;
        }

        return new BeneficiaryDto.BeneficiaryResponse(
                beneficiary.id(),
                beneficiary.recipientId(),
                beneficiary.nickname(),
                currency,
                beneficiary.createdAt()
        );
    }

    private BeneficiaryDto.BeneficiaryResponse toBeneficiaryResponse(Beneficiary beneficiary, Account account) {
        return new BeneficiaryDto.BeneficiaryResponse(
                beneficiary.id(),
                beneficiary.recipientId(),
                beneficiary.nickname(),
                String.valueOf(account.currency()),
                beneficiary.createdAt()
        );
    }
}
