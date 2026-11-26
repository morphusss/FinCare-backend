package com.fincarebackend.accounts;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;

import java.math.BigDecimal;
import java.util.List;

public interface AccountDao {

    Account createAccount(Account account) throws BadRequestException;

    Account changeBalance(Long accountId, BigDecimal amount) throws NotFoundException;

    Account findById(Long accountId) throws NotFoundException;

    Account findByAccountNumber(String accountNumber) throws NotFoundException;

    List<Account> findByUserId(Long userId);

    List<Account> findAll();

    boolean existsByAccountNumber(String accountNumber);

    void close(Long accountId);

    void froze(Long accountId);

    Account activate(Long accountId) throws NotFoundException;
}
