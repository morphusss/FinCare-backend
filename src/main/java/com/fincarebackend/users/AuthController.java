package com.fincarebackend.users;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    public record AuthResponse(String token, UserDto.UserResponse user) {}

    @PostMapping("/register")
    public ResponseEntity<UserDto.UserResponse> register(@Valid @RequestBody UserDto.RegisterRequest request) throws Exception {
        UserDto.UserResponse created = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody UserDto.LoginRequest request) throws Exception {
        UserDto.UserResponse user = userService.authenticate(request);
        // JwtService.generateToken(user) will replace the placeholder below in the security step
        return ResponseEntity.ok(new AuthResponse("PENDING_JWT_SETUP", user));
    }
}
