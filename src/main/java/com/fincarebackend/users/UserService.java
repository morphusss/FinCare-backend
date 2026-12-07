package com.fincarebackend.users;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.InvalidCredentialsException;
import com.fincarebackend.NotFoundException;
import com.fincarebackend.UserNotFoundException;
import com.fincarebackend.audits.AuditAction;
import com.fincarebackend.audits.AuditEntityType;
import com.fincarebackend.audits.AuditService;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final UserDao userDao;

    private final PasswordEncoder passwordEncoder;

    private final AuditService auditService;

    public UserService(UserDao userDao, PasswordEncoder passwordEncoder, @Lazy AuditService auditService) {
        this.userDao = userDao;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(rollbackFor = Exception.class)
    public UserDto.UserResponse register(UserDto.RegisterRequest request) throws BadRequestException {
        if (request == null)
            throw new BadRequestException("Registration request cannot be null");

        var newUser = new User(
                null,
                request.email(),
                passwordEncoder.encode(request.password()),
                request.firstName(),
                request.lastName(),
                User.Role.CUSTOMER,
                User.Status.PENDING
        );

        var saved = userDao.createUser(newUser);
        auditService.log(saved.id(), AuditAction.USER_REGISTERED,
                AuditEntityType.USER, saved.id(), "User registered");
        return toUserResponse(saved);
    }

    public UserDto.UserResponse authenticate(UserDto.LoginRequest request) throws InvalidCredentialsException, BadRequestException {
        if (request == null)
            throw new InvalidCredentialsException("Login request cannot be null");

        User user;

        try {
            user = userDao.findByEmail(request.email());
        } catch (NotFoundException e) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        if (!passwordEncoder.matches(request.password(), user.passwordHash()))
            throw new InvalidCredentialsException("Invalid email or password");


        if (user.status() == User.Status.PENDING)
            throw new InvalidCredentialsException("User account is awaiting admin approval");


        if (user.status() != User.Status.ACTIVE)
            throw new InvalidCredentialsException("User account is blocked");

        auditService.log(user.id(), AuditAction.USER_LOGIN,
                AuditEntityType.USER, user.id(), "User logged in");
        return toUserResponse(user);
    }

    @Transactional(rollbackFor = Exception.class)
    public UserDto.UserResponse updateUser(UserDto.UpdateRequest request, Long userId) throws BadRequestException, UserNotFoundException {
        if (request == null)
            throw new BadRequestException("Update request cannot be null");

        var user = rawFindById(userId);
        User newUpdatedUser;
        String updatedPasswordHash;
        String updatedEmail;
        String updatedFirstName;
        String updatedLastName;

        if (request.password() != null && !request.password().isBlank())
            updatedPasswordHash = passwordEncoder.encode(request.password());
        else
            updatedPasswordHash = user.passwordHash();

        if (request.email() != null && !request.email().isBlank())
            updatedEmail = request.email();
        else
            updatedEmail = user.email();

        if (request.firstName() != null && !request.firstName().isBlank())
            updatedFirstName = request.firstName();
        else
            updatedFirstName = user.firstName();

        if (request.lastName() != null && !request.lastName().isBlank())
            updatedLastName = request.lastName();
        else
            updatedLastName = user.lastName();

        var updated = new User(
                user.id(),
                updatedEmail,
                updatedPasswordHash,
                updatedFirstName,
                updatedLastName,
                user.role(),
                user.status()
        );

        try {
            newUpdatedUser = userDao.updateUser(updated);
        } catch (NotFoundException e) {
            throw new UserNotFoundException("User with id " + userId + " not found");
        }

        auditService.log(userId, AuditAction.USER_UPDATED, AuditEntityType.USER,
                newUpdatedUser.id(), "User profile updated");
        return toUserResponse(newUpdatedUser);
    }

    @Transactional(rollbackFor = Exception.class)
    public UserDto.AdminUserResponse updateRole(Long userId, User.Role role) throws BadRequestException, UserNotFoundException {
        if (role == null)
            throw new BadRequestException("Role cannot be null");

        var user = rawFindById(userId);
        User newUpdatedUser;

        var updated = new User(
                user.id(),
                user.email(),
                user.passwordHash(),
                user.firstName(),
                user.lastName(),
                role,
                user.status()
        );

        try {
            newUpdatedUser = userDao.updateUser(updated);
        } catch (NotFoundException e) {
            throw new UserNotFoundException("User with id " + userId + " not found");
        }

        return toAdminUserResponse(newUpdatedUser);
    }

    @Transactional(rollbackFor = Exception.class)
    public UserDto.AdminUserResponse activateUser(Long userId) throws UserNotFoundException, NotFoundException, BadRequestException {
        var user = rawFindById(userId);

        if (user.status() == User.Status.ACTIVE)
            throw new BadRequestException("Active user cannot be approved");

        var updated = userDao.activate(userId);
        auditService.log(userId, AuditAction.USER_ACTIVATED,
                AuditEntityType.USER, updated.id(), "User activated");
        return toAdminUserResponse(updated);
    }

    @Transactional(rollbackFor = Exception.class)
    public UserDto.AdminUserResponse deactivateUser(Long userId) throws UserNotFoundException, BadRequestException {
        var user = rawFindById(userId);

        if (user.status() == User.Status.SUSPENDED)
            throw new BadRequestException("Suspended users cannot be deactivated again");

        userDao.deactivate(userId);
        var updated = rawFindById(userId);
        auditService.log(userId, AuditAction.USER_DEACTIVATED, AuditEntityType.USER, updated.id(), "User deactivated");
        return toAdminUserResponse(updated);
    }

    private User rawFindById(Long userId) throws UserNotFoundException {
        try {
            return userDao.findById(userId);
        } catch (NotFoundException e) {
            throw new UserNotFoundException("User with id " + userId + " not found");
        }
    }

    public UserDto.UserResponse getUserById(Long userId) throws UserNotFoundException {
        return toUserResponse(rawFindById(userId));
    }

    public List<UserDto.AdminUserResponse> getAllUsers() {
        return userDao.findAll().stream()
                .map(this::toAdminUserResponse)
                .collect(Collectors.toList());
    }

    public List<UserDto.AdminUserResponse> getAllPending() {
        return userDao.findAll().stream()
                .filter(user -> user.status() == User.Status.PENDING)
                .map(this::toAdminUserResponse)
                .collect(Collectors.toList());
    }

    private UserDto.UserResponse toUserResponse(User user) {
        return new UserDto.UserResponse(
                user.id(),
                user.email(),
                user.firstName(),
                user.lastName(),
                String.valueOf(user.role()),
                String.valueOf(user.status())
        );
    }

    private UserDto.AdminUserResponse toAdminUserResponse(User user) {
        return new UserDto.AdminUserResponse(
                user.id(),
                user.email(),
                user.firstName(),
                user.lastName(),
                String.valueOf(user.role()),
                String.valueOf(user.status()),
                user.createdAt()
        );
    }
}
