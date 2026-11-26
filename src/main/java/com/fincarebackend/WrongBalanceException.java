package com.fincarebackend;

public class WrongBalanceException extends RuntimeException {
    public WrongBalanceException(String message) {
        super(message);
    }
}
