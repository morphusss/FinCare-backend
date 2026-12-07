package com.fincarebackend.transfers;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping
    public ResponseEntity<TransferDto.TransferResponse> transfer(
            Authentication authentication,
            @Valid @RequestBody TransferDto.TransferRequest request) throws Exception {
        Long userId = Long.parseLong(authentication.getName());
        TransferDto.TransferResponse response = transferService.transfer(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/deposit")
    public ResponseEntity<TransferDto.TransferResponse> deposit(
            Authentication authentication,
            @RequestParam Long adminAccountId,
            @Valid @RequestBody TransferDto.DepositRequest request) throws Exception {
        Long userId = Long.parseLong(authentication.getName());
        TransferDto.TransferResponse response = transferService.deposit(request, userId, adminAccountId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/account/{accountId}")
    public ResponseEntity<List<TransferDto.TransferResponse>> getAccountHistory(
            Authentication authentication,
            @PathVariable Long accountId) throws Exception {
        Long userId = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(transferService.getAllByAccountId(accountId, userId));
    }

    @GetMapping("/account/{accountId}/with/{counterpartyAccountId}")
    public ResponseEntity<List<TransferDto.TransferResponse>> getChatHistory(
            Authentication authentication,
            @PathVariable Long accountId,
            @PathVariable Long counterpartyAccountId) throws Exception {
        Long userId = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(transferService.getTransfersBetweenAccounts(accountId, counterpartyAccountId, userId));
    }
}
