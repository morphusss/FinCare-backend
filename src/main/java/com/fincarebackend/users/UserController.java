package com.fincarebackend.users;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.UserNotFoundException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ResponseEntity<UserDto.UserResponse> getCurrentUser(Authentication authentication) throws UserNotFoundException {
        Long userId = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(userService.getUserById(userId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserDto.UserResponse> getUserById(@PathVariable Long id) throws Exception {
        return ResponseEntity.ok(userService.getUserById(id));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<UserDto.AdminUserResponse>> getAllUsers() throws Exception {
        return ResponseEntity.ok(userService.getAllUsers());
    }


    @PutMapping("/me")
    public ResponseEntity<UserDto.UserResponse> updateCurrentUser(
            Authentication authentication,
            @RequestBody UserDto.UpdateRequest request) throws BadRequestException, UserNotFoundException {
        Long userId = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(userService.updateUser(request, userId));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserDto.UserResponse> updateUserById(
            @PathVariable Long id,
            @RequestBody UserDto.UpdateRequest request) throws BadRequestException, UserNotFoundException {
        return ResponseEntity.ok(userService.updateUser(request, id));
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserDto.AdminUserResponse> updateUserRole(
            @PathVariable Long id,
            @RequestParam User.Role role) throws BadRequestException, UserNotFoundException {
        return ResponseEntity.ok(userService.updateRole(id, role));
    }

    @PatchMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserDto.AdminUserResponse> activateUser(@PathVariable Long id) throws Exception {
        return ResponseEntity.ok(userService.activateUser(id));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserDto.AdminUserResponse> deactivateUser(@PathVariable Long id) throws Exception {
        return ResponseEntity.ok(userService.deactivateUser(id));
    }
}
