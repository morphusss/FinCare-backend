package com.fincarebackend.transfers;


import com.TestFactory;
import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import com.fincarebackend.accounts.Account;
import com.fincarebackend.accounts.PostgresAccountDao;
import com.fincarebackend.users.PostgresUserDao;
import com.fincarebackend.users.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;

class PostgresTransferDaoTest extends TransferDaoTest {

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() throws BadRequestException, NotFoundException {
        var postgres = TestFactory.INSTANCE.getPostgres();

        var dataSource = new PGSimpleDataSource();
        dataSource.setUser(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());
        dataSource.setUrl(postgres.getJdbcUrl());
        dataSource.setStringType("unspecified");

        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.transferDao = new PostgresTransferDao(this.jdbcTemplate);

        var userDao = new PostgresUserDao(this.jdbcTemplate);
        var accountDao = new PostgresAccountDao(this.jdbcTemplate);

        User senderOwner = userDao.createUser(new User(
                null,
                "sender-" + TestFactory.uniqueSuffix() + "@test.fincare.local",
                "Hash",
                "Anton",
                "Kovac",
                User.Role.CUSTOMER,
                User.Status.ACTIVE
        ));
        User recipientOwner = userDao.createUser(new User(
                null,
                "recipient-" + TestFactory.uniqueSuffix() + "@test.fincare.local",
                "Hash",
                "Elena",
                "Novak",
                User.Role.CUSTOMER,
                User.Status.ACTIVE
        ));

        Account sender = accountDao.createAccount(new Account(
                null,
                senderOwner.id(),
                "SK-TRF-" + TestFactory.uniqueSuffix(),
                Account.Currency.EUR,
                new BigDecimal("1000.00"),
                Account.Status.ACTIVE
        ));
        Account recipient = accountDao.createAccount(new Account(
                null,
                recipientOwner.id(),
                "SK-TRF-" + TestFactory.uniqueSuffix(),
                Account.Currency.EUR,
                new BigDecimal("500.00"),
                Account.Status.ACTIVE
        ));
        Account third = accountDao.createAccount(new Account(
                null,
                recipientOwner.id(),
                "SK-TRF-" + TestFactory.uniqueSuffix(),
                Account.Currency.EUR,
                new BigDecimal("250.00"),
                Account.Status.ACTIVE
        ));

        this.senderAccountId = sender.id();
        this.recipientAccountId = recipient.id();
        this.thirdAccountId = third.id();
    }

    @AfterEach
    void tearDown() {
        this.jdbcTemplate.update(
                "DELETE FROM transfers WHERE sender_account_id IN (?, ?, ?) OR recipient_account_id IN (?, ?, ?)",
                this.senderAccountId,
                this.recipientAccountId,
                this.thirdAccountId,
                this.senderAccountId,
                this.recipientAccountId,
                this.thirdAccountId
        );
        this.jdbcTemplate.update(
                "DELETE FROM accounts WHERE id IN (?, ?, ?)",
                this.senderAccountId,
                this.recipientAccountId,
                this.thirdAccountId
        );
        this.jdbcTemplate.update("DELETE FROM users WHERE email LIKE '%@test.fincare.local'");
    }
}
