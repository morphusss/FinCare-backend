package com.fincarebackend.accounts;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    public ResponseEntity<AccountDto.AccountResponse> createAccount(
            Authentication authentication,
            @Valid @RequestBody AccountDto.CreateAccountRequest request) throws Exception {
        Long userId = Long.parseLong(authentication.getName());
        AccountDto.AccountResponse created = accountService.createAccount(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<AccountDto.AccountResponse>> getMyAccounts(Authentication authentication) throws Exception {
        Long userId = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(accountService.getUserAccounts(userId));
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<AccountDto.AccountResponse> getAccountById(
            Authentication authentication,
            @PathVariable Long accountId) throws Exception {
        Long userId = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(accountService.getAccountById(accountId, userId));
    }

    @PatchMapping("/{accountId}/close")
    public ResponseEntity<AccountDto.AccountResponse> closeAccount(
            Authentication authentication,
            @PathVariable Long accountId) throws Exception {
        Long userId = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(accountService.closeAccount(accountId, userId));
    }

    @PatchMapping("/{accountId}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AccountDto.AccountResponse> activateAccount(@PathVariable Long accountId) throws Exception {
        return ResponseEntity.ok(accountService.activateAccount(accountId));
    }

    @PatchMapping("/{accountId}/freeze")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AccountDto.AdminAccountResponse> freezeAccount(@PathVariable Long accountId) throws Exception {
        return ResponseEntity.ok(accountService.freezeAccount(accountId));
    }
}
