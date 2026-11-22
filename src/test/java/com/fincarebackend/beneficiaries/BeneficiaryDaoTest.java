package com.fincarebackend.beneficiaries;

import com.TestFactory;
import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public abstract class BeneficiaryDaoTest {

    protected BeneficiaryDao beneficiaryDao;
    protected Long testUserId;
    protected Long recipientAccountId;
    protected Long secondRecipientAccountId;

    protected String uniqueNickname() {
        return "Friend-" + TestFactory.uniqueSuffix();
    }

    protected Beneficiary beneficiary(String nickname) {
        return new Beneficiary(
                null,
                testUserId,
                recipientAccountId,
                nickname
        );
    }

    protected Beneficiary beneficiary(Long userId, Long toAccountId, String nickname) {
        return new Beneficiary(
                null,
                userId,
                toAccountId,
                nickname
        );
    }

    @Test
    void createBeneficiaryValidBeneficiarySavesAndGeneratesId() throws BadRequestException {
        String nickname = uniqueNickname();
        var newBeneficiary = beneficiary(nickname);

        var created = beneficiaryDao.createBeneficiary(newBeneficiary);

        assertNotNull(created);
        assertNotNull(created.id());
        assertTrue(created.id() > 0);
        assertEquals(testUserId, created.userId());
        assertEquals(recipientAccountId, created.recipientId());
        assertEquals(nickname, created.nickname());
    }

    @Test
    void createBeneficiaryNullBeneficiaryThrowsBadRequestException() {
        assertThrows(BadRequestException.class, () -> beneficiaryDao.createBeneficiary(null));
    }

    @Test
    void createBeneficiaryDuplicateUserAndRecipientThrowsBadRequestException() throws BadRequestException {
        beneficiaryDao.createBeneficiary(beneficiary(uniqueNickname()));

        assertThrows(
                BadRequestException.class,
                () -> beneficiaryDao.createBeneficiary(beneficiary(uniqueNickname()))
        );
    }

    @Test
    void createBeneficiaryMultipleRecipientsForSameUserSucceeds() throws BadRequestException {
        String firstNickname = uniqueNickname();
        String secondNickname = uniqueNickname();

        var first = beneficiaryDao.createBeneficiary(beneficiary(testUserId, recipientAccountId, firstNickname));
        var second = beneficiaryDao.createBeneficiary(beneficiary(testUserId, secondRecipientAccountId, secondNickname));
        List<Beneficiary> userBeneficiaries = beneficiaryDao.findByUserId(testUserId);

        assertEquals(2, userBeneficiaries.size());
        assertTrue(userBeneficiaries.stream().anyMatch(b -> b.id().equals(first.id()) && b.nickname().equals(firstNickname)));
        assertTrue(userBeneficiaries.stream().anyMatch(b -> b.id().equals(second.id()) && b.nickname().equals(secondNickname)));
    }

    @Test
    void findByIdExistingBeneficiaryReturnsAllPersistedFields() throws BadRequestException, NotFoundException {
        String nickname = uniqueNickname();
        var created = beneficiaryDao.createBeneficiary(beneficiary(nickname));

        var found = beneficiaryDao.findById(created.id());

        assertEquals(created.id(), found.id());
        assertEquals(testUserId, found.userId());
        assertEquals(recipientAccountId, found.recipientId());
        assertEquals(nickname, found.nickname());
        assertNotNull(found.createdAt());
    }

    @Test
    void findByIdMissingBeneficiaryThrowsNotFoundException() {
        Long nonExistentId = 999_999_999L;

        assertThrows(NotFoundException.class, () -> beneficiaryDao.findById(nonExistentId));
    }

    @Test
    void findByUserIdUserWithBeneficiariesReturnsAllUserBeneficiaries() throws BadRequestException {
        var first = beneficiaryDao.createBeneficiary(beneficiary(testUserId, recipientAccountId, uniqueNickname()));
        var second = beneficiaryDao.createBeneficiary(beneficiary(testUserId, secondRecipientAccountId, uniqueNickname()));

        List<Beneficiary> found = beneficiaryDao.findByUserId(testUserId);

        assertEquals(2, found.size());
        assertTrue(found.stream().anyMatch(b -> b.id().equals(first.id())));
        assertTrue(found.stream().anyMatch(b -> b.id().equals(second.id())));
    }

    @Test
    void findByUserIdUserWithoutBeneficiariesReturnsEmptyList() {
        Long userWithoutBeneficiaries = 999_999_999L;

        List<Beneficiary> found = beneficiaryDao.findByUserId(userWithoutBeneficiaries);

        assertTrue(found.isEmpty());
    }

    @Test
    void updateBeneficiaryNicknameExistingBeneficiaryPersistsNewNickname() throws BadRequestException, NotFoundException {
        var created = beneficiaryDao.createBeneficiary(beneficiary(uniqueNickname()));
        String updatedNickname = uniqueNickname();
        var modified = created.withNickname(updatedNickname);

        var updated = beneficiaryDao.updateBeneficiaryNickname(modified);
        var reloaded = beneficiaryDao.findById(created.id());

        assertEquals(created.id(), updated.id());
        assertEquals(updatedNickname, updated.nickname());
        assertEquals(updatedNickname, reloaded.nickname());
    }

    @Test
    void updateBeneficiaryNicknameNullBeneficiaryThrowsBadRequestException() {
        assertThrows(BadRequestException.class, () -> beneficiaryDao.updateBeneficiaryNickname(null));
    }

    @Test
    void updateBeneficiaryNicknameMissingIdThrowsBadRequestException() {
        var withoutId = beneficiary(uniqueNickname());

        assertThrows(BadRequestException.class, () -> beneficiaryDao.updateBeneficiaryNickname(withoutId));
    }

    @Test
    void updateBeneficiaryNicknameNonExistentIdThrowsNotFoundException() {
        var nonExistent = new Beneficiary(999_999_999L, testUserId, recipientAccountId, uniqueNickname());

        assertThrows(NotFoundException.class, () -> beneficiaryDao.updateBeneficiaryNickname(nonExistent));
    }

    @Test
    void deleteBeneficiaryExistingBeneficiaryRemovesRecord() throws BadRequestException {
        var created = beneficiaryDao.createBeneficiary(beneficiary(uniqueNickname()));

        beneficiaryDao.delete(created.id());

        assertThrows(NotFoundException.class, () -> beneficiaryDao.findById(created.id()));
    }

    @Test
    void deleteByUserIdExistingBeneficiariesRemovesAllForUser() throws BadRequestException {
        beneficiaryDao.createBeneficiary(beneficiary(testUserId, recipientAccountId, uniqueNickname()));
        beneficiaryDao.createBeneficiary(beneficiary(testUserId, secondRecipientAccountId, uniqueNickname()));

        beneficiaryDao.deleteByUserId(testUserId);

        assertTrue(beneficiaryDao.findByUserId(testUserId).isEmpty());
    }

    @Test
    void updateBeneficiaryNicknameWhitespaceOnlyThrowsBadRequestException() throws BadRequestException {
        var created = beneficiaryDao.createBeneficiary(beneficiary("Valid Nickname"));
        var blankNickname = new Beneficiary(
                created.id(),
                created.userId(),
                created.recipientId(),
                "   "
        );

        assertThrows(BadRequestException.class, () -> beneficiaryDao.updateBeneficiaryNickname(blankNickname));
    }

    @Test
    void updateBeneficiaryNicknameMissingIdThrowsNotFoundException() {
        var nonExistent = new Beneficiary(
                999_999_999L,
                testUserId,
                recipientAccountId,
                "New Nickname"
        );

        assertThrows(NotFoundException.class, () -> beneficiaryDao.updateBeneficiaryNickname(nonExistent));
    }

    @Test
    void createBeneficiaryDuplicatePairThrowsBadRequestException() throws BadRequestException {
        beneficiaryDao.createBeneficiary(beneficiary("First Nickname"));

        assertThrows(BadRequestException.class, () -> beneficiaryDao.createBeneficiary(beneficiary("Second Nickname")));
    }
}
