package com.fincarebackend.beneficiaries;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;

import java.util.List;

public interface BeneficiaryDao {

    Beneficiary createBeneficiary(Beneficiary beneficiary) throws BadRequestException;

    Beneficiary updateBeneficiaryNickname(Beneficiary beneficiary) throws BadRequestException, NotFoundException;

    List<Beneficiary> findByUserId(Long userId);

    Beneficiary findById(Long id) throws NotFoundException;

    boolean existsByUserIdAndAccountId(Long userId, Long beneficiaryAccountId);

    void delete(Long id);

    void deleteByUserId(Long userId);
}
