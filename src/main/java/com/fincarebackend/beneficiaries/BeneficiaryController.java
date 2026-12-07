package com.fincarebackend.beneficiaries;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/beneficiaries")
public class BeneficiaryController {

    private final BeneficiaryService beneficiaryService;

    public BeneficiaryController(BeneficiaryService beneficiaryService) {
        this.beneficiaryService = beneficiaryService;
    }

    @PostMapping
    public ResponseEntity<BeneficiaryDto.BeneficiaryResponse> addBeneficiary(
            Authentication authentication,
            @Valid @RequestBody BeneficiaryDto.CreateBeneficiaryRequest request) throws Exception {
        Long userId = Long.parseLong(authentication.getName());
        BeneficiaryDto.BeneficiaryResponse created = beneficiaryService.addBeneficiary(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<BeneficiaryDto.BeneficiaryResponse>> getMyBeneficiaries(Authentication authentication) throws Exception {
        Long userId = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(beneficiaryService.getUserBeneficiaries(userId));
    }

    @PutMapping("/{beneficiaryId}")
    public ResponseEntity<BeneficiaryDto.BeneficiaryResponse> updateBeneficiary(
            Authentication authentication,
            @PathVariable Long beneficiaryId,
            @Valid @RequestBody BeneficiaryDto.UpdateBeneficiaryRequest request) throws Exception {
        Long userId = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(beneficiaryService.updateBeneficiary(beneficiaryId, request, userId));
    }

    @DeleteMapping("/{beneficiaryId}")
    public ResponseEntity<Void> deleteBeneficiary(
            Authentication authentication,
            @PathVariable Long beneficiaryId) throws Exception {
        Long userId = Long.parseLong(authentication.getName());
        beneficiaryService.deleteBeneficiary(userId, beneficiaryId);
        return ResponseEntity.noContent().build();
    }
}