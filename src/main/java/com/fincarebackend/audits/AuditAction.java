package com.fincarebackend.audits;

public enum AuditAction {
    // User actions
    USER_REGISTERED,
    USER_LOGIN,
    USER_LOGIN_FAILED,
    USER_UPDATED,
    USER_ACTIVATED,
    USER_DEACTIVATED,

    // Account actions
    ACCOUNT_CREATED,
    ACCOUNT_ACTIVATED,
    ACCOUNT_FROZEN,
    ACCOUNT_UNFROZEN,
    ACCOUNT_CLOSED,

    // Transfer & Deposit actions
    TRANSFER_COMPLETED,
    DEPOSIT_COMPLETED,

    // Beneficiary actions
    BENEFICIARY_ADDED,
    BENEFICIARY_UPDATED,
    BENEFICIARY_DELETED
}
