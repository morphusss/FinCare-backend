package com.fincarebackend.users;

import com.TestFactory;
import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public abstract class UserDaoTest {

    protected UserDao userDao;

    protected User user(String email) {
        return new User(null, email, "Hash", "Anton",
                "Kovac", User.Role.CUSTOMER, User.Status.ACTIVE);
    }

    protected User user(String email, User.Role role, User.Status status) {
        return new User(null, email, "Hash", "Anton",
                "Kovac", role, status);
    }

    protected String uniqueEmail() {
        return "user-" + TestFactory.uniqueSuffix() + "@test.fincare.local";
    }

    @Test
    void createValidUserSavesAndGeneratesId() throws BadRequestException, NotFoundException {
        String email = uniqueEmail();
        var newUser = user(email);

        var created = userDao.createUser(newUser);

        assertNotNull(created);
        assertNotNull(created.id());
        assertTrue(created.id() > 0);
        assertEquals(email, created.email());
    }

    @Test
    void findByIdExistingUserReturnsAllPersistedFields() throws BadRequestException, NotFoundException {
        String email = uniqueEmail();
        var toCreate = new User(
                null,
                email,
                "hashedSecret123",
                "Brandon",
                "Whitehouse",
                User.Role.ADMIN,
                User.Status.PENDING
        );

        var created = userDao.createUser(toCreate);

        var found = userDao.findById(created.id());

        assertEquals(created.id(), found.id());
        assertEquals(email, found.email());
        assertEquals("hashedSecret123", found.passwordHash());
        assertEquals("Brandon", found.firstName());
        assertEquals("Whitehouse", found.lastName());
        assertEquals(User.Role.ADMIN, found.role());
        assertEquals(User.Status.PENDING, found.status());
        assertNotNull(found.createdAt());
    }

    @Test
    void findByIdMissingUserThrowsNotFoundException() {
        Long nonExistentId = 999_999_999L;

        assertThrows(NotFoundException.class, () -> userDao.findById(nonExistentId));
    }

    @Test
    void findByEmailExistingUserReturnsMatchingUser() throws BadRequestException, NotFoundException {
        String email = uniqueEmail();
        var created = userDao.createUser(user(email));

        var found = userDao.findByEmail(email);

        assertEquals(created.id(), found.id());
        assertEquals(email, found.email());
        assertEquals("Anton", found.firstName());
        assertEquals("Kovac", found.lastName());
    }

    @Test
    void findByEmailMissingEmailThrowsNotFoundException() {
        String missingEmail = uniqueEmail();

        assertThrows(NotFoundException.class, () -> userDao.findByEmail(missingEmail));
    }

    @Test
    void updateActiveUserPersistsUpdatedFields() throws BadRequestException, NotFoundException {
        String updatedEmail = uniqueEmail();
        var created = userDao.createUser(user(uniqueEmail(), User.Role.CUSTOMER, User.Status.ACTIVE));

        var modified = new User(
                created.id(),
                updatedEmail,
                "newHash456",
                "Marek",
                "Horvath",
                User.Role.ADMIN,
                User.Status.ACTIVE,
                created.createdAt()
        );

        var updated = userDao.updateUser(modified);
        var reloaded = userDao.findById(created.id());

        assertEquals(created.id(), updated.id());
        assertEquals(updatedEmail, reloaded.email());
        assertEquals("newHash456", reloaded.passwordHash());
        assertEquals("Marek", reloaded.firstName());
        assertEquals("Horvath", reloaded.lastName());
        assertEquals(User.Role.ADMIN, reloaded.role());
        assertEquals(User.Status.ACTIVE, reloaded.status());
    }

    @Test
    void updateNonActiveUserThrowsBadRequestException() throws BadRequestException {
        var pendingUser = userDao.createUser(user(uniqueEmail(), User.Role.CUSTOMER, User.Status.PENDING));
        var attemptUpdate = new User(
                pendingUser.id(),
                pendingUser.email(),
                "newHash",
                "Updated",
                "Name",
                User.Role.CUSTOMER,
                User.Status.PENDING,
                pendingUser.createdAt()
        );

        assertThrows(BadRequestException.class, () -> userDao.updateUser(attemptUpdate));
    }

    @Test
    void createDuplicateEmailThrowsBadRequestException() throws BadRequestException {
        String duplicateEmail = uniqueEmail();
        userDao.createUser(user(duplicateEmail));

        assertThrows(BadRequestException.class, () -> userDao.createUser(user(duplicateEmail)));
    }

    @Test
    void enumMappingAllRolesAndStatusesPersistAndReadAccurately() throws BadRequestException, NotFoundException {
        var adminPending = userDao.createUser(user(uniqueEmail(), User.Role.ADMIN, User.Status.PENDING));
        var customerSuspended = userDao.createUser(user(uniqueEmail(), User.Role.CUSTOMER, User.Status.SUSPENDED));
        var customerActive = userDao.createUser(user(uniqueEmail(), User.Role.CUSTOMER, User.Status.ACTIVE));

        assertEquals(User.Role.ADMIN, userDao.findById(adminPending.id()).role());
        assertEquals(User.Status.PENDING, userDao.findById(adminPending.id()).status());

        assertEquals(User.Role.CUSTOMER, userDao.findById(customerSuspended.id()).role());
        assertEquals(User.Status.SUSPENDED, userDao.findById(customerSuspended.id()).status());

        assertEquals(User.Role.CUSTOMER, userDao.findById(customerActive.id()).role());
        assertEquals(User.Status.ACTIVE, userDao.findById(customerActive.id()).status());
    }

    @Test
    void activatePendingUserUpdatesStatusToActive() throws BadRequestException, NotFoundException {
        var pendingUser = userDao.createUser(user(uniqueEmail(), User.Role.CUSTOMER, User.Status.PENDING));

        var activated = userDao.activate(pendingUser.id());

        assertEquals(User.Status.ACTIVE, activated.status());
        assertEquals(User.Status.ACTIVE, userDao.findById(pendingUser.id()).status());
    }

    @Test
    void findAllMultipleUsersExistContainsCreatedUsersWithoutOrderAssumption() throws BadRequestException {
        var first = userDao.createUser(user(uniqueEmail()));
        var second = userDao.createUser(user(uniqueEmail()));

        List<User> allUsers = userDao.findAll();

        assertTrue(allUsers.size() >= 2);
        assertTrue(allUsers.stream().anyMatch(u -> u.id().equals(first.id()) && u.email().equals(first.email())));
        assertTrue(allUsers.stream().anyMatch(u -> u.id().equals(second.id()) && u.email().equals(second.email())));
    }

    @Test
    void deactivateActiveUserUpdatesStatusToSuspended() throws BadRequestException, NotFoundException {
        var activeUser = userDao.createUser(user(uniqueEmail(), User.Role.CUSTOMER, User.Status.ACTIVE));

        userDao.deactivate(activeUser.id());

        var reloaded = userDao.findById(activeUser.id());
        assertEquals(User.Status.SUSPENDED, reloaded.status());
    }

    @Test
    void updateUserNullStatusThrowsBadRequestException() throws BadRequestException {
        var created = userDao.createUser(user(uniqueEmail()));
        var withNullStatus = new User(
                created.id(),
                created.email(),
                created.passwordHash(),
                created.firstName(),
                created.lastName(),
                created.role(),
                null
        );

        assertThrows(BadRequestException.class, () -> userDao.updateUser(withNullStatus));
    }

    @Test
    void updateUserSuspendedUserThrowsBadRequestException() throws BadRequestException {
        var created = userDao.createUser(user(uniqueEmail()));
        userDao.deactivate(created.id());
        var updatedFields = new User(
                created.id(),
                created.email(),
                created.passwordHash(),
                "UpdatedName",
                created.lastName(),
                created.role(),
                User.Status.ACTIVE
        );

        assertThrows(BadRequestException.class, () -> userDao.updateUser(updatedFields));
    }

    @Test
    void createUserDuplicateEmailThrowsBadRequestException() throws BadRequestException {
        String email = uniqueEmail();
        userDao.createUser(user(email));

        assertThrows(BadRequestException.class, () -> userDao.createUser(user(email)));
    }
}
