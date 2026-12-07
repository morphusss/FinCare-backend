package com.fincarebackend.users;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.InvalidCredentialsException;
import com.fincarebackend.NotFoundException;
import com.fincarebackend.UserNotFoundException;
import com.fincarebackend.audits.AuditAction;
import com.fincarebackend.audits.AuditEntityType;
import com.fincarebackend.audits.AuditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserDao userDao;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private UserService userService;

    private User buildUser(Long id, String email, String hash, User.Role role, User.Status status) {
        return new User(id, email, hash, "John", "Doe", role, status, Instant.now());
    }

    @Test
    void register_validRequest_encodesPasswordAndSetsPendingCustomer() throws BadRequestException {
        var request = new UserDto.RegisterRequest("john@example.com", "secret123", "John", "Doe");

        when(passwordEncoder.encode("secret123")).thenReturn("hashed_secret");
        when(userDao.createUser(any(User.class))).thenAnswer(inv -> {
            User arg = inv.getArgument(0);
            return new User(1L, arg.email(), arg.passwordHash(), arg.firstName(), arg.lastName(), arg.role(), arg.status());
        });

        UserDto.UserResponse response = userService.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userDao).createUser(captor.capture());
        var passedToDao = captor.getValue();

        assertNull(passedToDao.id());
        assertEquals("hashed_secret", passedToDao.passwordHash());
        assertEquals(User.Role.CUSTOMER, passedToDao.role());
        assertEquals(User.Status.PENDING, passedToDao.status());

        assertEquals(1L, response.id());
        assertEquals("john@example.com", response.email());
        assertEquals("PENDING", response.status());
        verify(auditService).log(1L, AuditAction.USER_REGISTERED, AuditEntityType.USER, 1L, "User registered");
    }

    @Test
    void register_nullRequest_throwsBadRequestException() {
        assertThrows(BadRequestException.class, () -> userService.register(null));
        verifyNoInteractions(userDao, passwordEncoder);
    }

    @Test
    void authenticate_activeUserWithValidCredentials_returnsUserResponse() throws NotFoundException, InvalidCredentialsException, BadRequestException {
        var request = new UserDto.LoginRequest("john@example.com", "secret123");
        var user = buildUser(1L, "john@example.com", "hashed_secret", User.Role.CUSTOMER, User.Status.ACTIVE);

        when(userDao.findByEmail("john@example.com")).thenReturn(user);
        when(passwordEncoder.matches("secret123", "hashed_secret")).thenReturn(true);

        UserDto.UserResponse response = userService.authenticate(request);

        assertEquals(1L, response.id());
        assertEquals("john@example.com", response.email());
        assertEquals("ACTIVE", response.status());
        verify(auditService).log(1L, AuditAction.USER_LOGIN, AuditEntityType.USER, 1L, "User logged in");
    }

    @Test
    void authenticate_nullRequest_throwsInvalidCredentialsException() {
        assertThrows(InvalidCredentialsException.class, () -> userService.authenticate(null));
    }

    @Test
    void authenticate_unknownEmail_throwsInvalidCredentialsException() throws NotFoundException {
        var request = new UserDto.LoginRequest("missing@example.com", "secret123");
        when(userDao.findByEmail("missing@example.com")).thenThrow(new NotFoundException("Not found"));

        assertThrows(InvalidCredentialsException.class, () -> userService.authenticate(request));
    }

    @Test
    void authenticate_wrongPassword_throwsInvalidCredentialsException() throws NotFoundException {
        var request = new UserDto.LoginRequest("john@example.com", "wrongPass");
        var user = buildUser(1L, "john@example.com", "hashed_secret", User.Role.CUSTOMER, User.Status.ACTIVE);

        when(userDao.findByEmail("john@example.com")).thenReturn(user);
        when(passwordEncoder.matches("wrongPass", "hashed_secret")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class, () -> userService.authenticate(request));
    }

    @Test
    void authenticate_pendingUser_throwsInvalidCredentialsException() throws NotFoundException {
        var request = new UserDto.LoginRequest("john@example.com", "secret123");
        var user = buildUser(1L, "john@example.com", "hashed_secret", User.Role.CUSTOMER, User.Status.PENDING);

        when(userDao.findByEmail("john@example.com")).thenReturn(user);
        when(passwordEncoder.matches("secret123", "hashed_secret")).thenReturn(true);

        assertThrows(InvalidCredentialsException.class, () -> userService.authenticate(request));
    }

    @Test
    void authenticate_suspendedUser_throwsInvalidCredentialsException() throws NotFoundException {
        var request = new UserDto.LoginRequest("john@example.com", "secret123");
        var user = buildUser(1L, "john@example.com", "hashed_secret", User.Role.CUSTOMER, User.Status.SUSPENDED);

        when(userDao.findByEmail("john@example.com")).thenReturn(user);
        when(passwordEncoder.matches("secret123", "hashed_secret")).thenReturn(true);

        assertThrows(InvalidCredentialsException.class, () -> userService.authenticate(request));
    }

    @Test
    void updateUser_partialUpdateWithBlankFields_keepsExistingValuesAndHashesNewPassword() throws NotFoundException, BadRequestException, UserNotFoundException {
        var existing = buildUser(1L, "old@example.com", "old_hash", User.Role.CUSTOMER, User.Status.ACTIVE);
        var request = new UserDto.UpdateRequest("new@example.com", "newPass123", "Jane", "", null, null);
        when(userDao.findById(1L)).thenReturn(existing);
        when(passwordEncoder.encode("newPass123")).thenReturn("new_hash");
        when(userDao.updateUser(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserDto.UserResponse response = userService.updateUser(request, 1L);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userDao).updateUser(captor.capture());
        var updated = captor.getValue();

        assertEquals("new@example.com", updated.email());
        assertEquals("new_hash", updated.passwordHash());
        assertEquals("Jane", updated.firstName());
        assertEquals("Doe", updated.lastName());
        assertEquals("Jane", response.firstName());
        verify(auditService).log(1L, AuditAction.USER_UPDATED, AuditEntityType.USER, 1L, "User profile updated");
    }

    @Test
    void updateUser_blankPassword_keepsExistingPasswordHash() throws NotFoundException, UserNotFoundException, BadRequestException {
        var existing = buildUser(1L, "old@example.com", "old_hash", User.Role.CUSTOMER, User.Status.ACTIVE);
        var request = new UserDto.UpdateRequest("old@example.com", "", "Jane", "Smith", null, null);

        when(userDao.findById(1L)).thenReturn(existing);
        when(userDao.updateUser(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        userService.updateUser(request, 1L);

        verify(passwordEncoder, never()).encode(any());
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userDao).updateUser(captor.capture());
        assertEquals("old_hash", captor.getValue().passwordHash());
        verify(auditService).log(1L, AuditAction.USER_UPDATED, AuditEntityType.USER, 1L, "User profile updated");
    }

    @Test
    void updateUser_userNotFound_throwsUserNotFoundException() throws NotFoundException {
        var request = new UserDto.UpdateRequest("jane@example.com", "newPass123", "Jane", "Smith", null, null);
        when(userDao.findById(99L)).thenThrow(new NotFoundException("Not found"));

        assertThrows(UserNotFoundException.class, () -> userService.updateUser(request, 99L));
    }

    @Test
    void updateRole_validRole_preservesUserFieldsAndUpdatesRole() throws BadRequestException, NotFoundException, UserNotFoundException {
        var existing = buildUser(1L, "john@example.com", "hashed_secret", User.Role.CUSTOMER, User.Status.ACTIVE);
        when(userDao.findById(1L)).thenReturn(existing);
        when(userDao.updateUser(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserDto.AdminUserResponse response = userService.updateRole(1L, User.Role.ADMIN);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userDao).updateUser(captor.capture());
        User updated = captor.getValue();

        assertEquals("john@example.com", updated.email());
        assertEquals("hashed_secret", updated.passwordHash());
        assertEquals("John", updated.firstName());
        assertEquals("Doe", updated.lastName());
        assertEquals(User.Role.ADMIN, updated.role());
        assertEquals("ADMIN", response.role());
    }

    @Test
    void updateRole_nullRole_throwsBadRequestException() {
        assertThrows(BadRequestException.class, () -> userService.updateRole(1L, null));
        verifyNoInteractions(userDao);
    }

    @Test
    void activateUser_pendingUser_activatesAndReturnsAdminResponse() throws NotFoundException, UserNotFoundException, BadRequestException {
        var pending = buildUser(1L, "john@example.com", "hash", User.Role.CUSTOMER, User.Status.PENDING);
        var active = buildUser(1L, "john@example.com", "hash", User.Role.CUSTOMER, User.Status.ACTIVE);

        when(userDao.findById(1L)).thenReturn(pending);
        when(userDao.activate(1L)).thenReturn(active);

        UserDto.AdminUserResponse response = userService.activateUser(1L);

        assertEquals("ACTIVE", response.status());
        verify(userDao).activate(1L);
        verify(auditService).log(1L, AuditAction.USER_ACTIVATED, AuditEntityType.USER, 1L, "User activated");
    }

    @Test
    void activateUser_alreadyActive_throwsIllegalStateException() throws NotFoundException {
        var active = buildUser(1L, "john@example.com", "hash", User.Role.CUSTOMER, User.Status.ACTIVE);
        when(userDao.findById(1L)).thenReturn(active);

        assertThrows(BadRequestException.class, () -> userService.activateUser(1L));
        verify(userDao, never()).activate(any());
    }

    @Test
    void deactivateUser_activeUser_suspendsAndReturnsUpdatedAdminResponse() throws NotFoundException, UserNotFoundException, BadRequestException {
        var active = buildUser(1L, "john@example.com", "hash", User.Role.CUSTOMER, User.Status.ACTIVE);
        var suspended = buildUser(1L, "john@example.com", "hash", User.Role.CUSTOMER, User.Status.SUSPENDED);

        when(userDao.findById(1L)).thenReturn(active, suspended);

        UserDto.AdminUserResponse response = userService.deactivateUser(1L);

        assertEquals("SUSPENDED", response.status());
        verify(userDao).deactivate(1L);
        verify(auditService).log(1L, AuditAction.USER_DEACTIVATED, AuditEntityType.USER, 1L, "User deactivated");
    }

    @Test
    void deactivateUser_alreadySuspended_throwsIllegalStateException() throws NotFoundException {
        var suspended = buildUser(1L, "john@example.com", "hash", User.Role.CUSTOMER, User.Status.SUSPENDED);
        when(userDao.findById(1L)).thenReturn(suspended);

        assertThrows(BadRequestException.class, () -> userService.deactivateUser(1L));
        verify(userDao, never()).deactivate(any());
    }

    @Test
    void getAllPending_filtersOnlyPendingUsers() {
        var u1 = buildUser(1L, "a@example.com", "h", User.Role.CUSTOMER, User.Status.PENDING);
        var u2 = buildUser(2L, "b@example.com", "h", User.Role.CUSTOMER, User.Status.ACTIVE);
        var u3 = buildUser(3L, "c@example.com", "h", User.Role.CUSTOMER, User.Status.SUSPENDED);

        when(userDao.findAll()).thenReturn(List.of(u1, u2, u3));

        List<UserDto.AdminUserResponse> pending = userService.getAllPending();

        assertEquals(1, pending.size());
        assertEquals(1L, pending.get(0).id());
    }
}