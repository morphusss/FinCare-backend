package com.fincarebackend.accounts;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;

import java.math.BigDecimal;
import java.util.List;

public interface AccountDao {

    Account create(Account account) throws BadRequestException, NotFoundException;

    Account update(Account account) throws BadRequestException, NotFoundException;

    int changeBalance(Long accountId, BigDecimal amount) throws BadRequestException, NotFoundException;

    Account findById(Long accountId) throws NotFoundException;

    List<Account> findAll();

    void close(Long accountId);

    void froze(Long accountId);

    Account activate(Long accountId) throws NotFoundException;
}
