package com.fincarebackend.beneficiaries;

import com.TestFactory;
import com.fincarebackend.BadRequestException;
import com.fincarebackend.accounts.Account;
import com.fincarebackend.accounts.PostgresAccountDao;
import com.fincarebackend.users.PostgresUserDao;
import com.fincarebackend.users.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;

class PostgresBeneficiaryDaoTest extends BeneficiaryDaoTest {

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() throws BadRequestException {
        var postgres = TestFactory.INSTANCE.getPostgres();

        var dataSource = new PGSimpleDataSource();
        dataSource.setUser(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());
        dataSource.setUrl(postgres.getJdbcUrl());
        dataSource.setStringType("unspecified");

        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.beneficiaryDao = new PostgresBeneficiaryDao(this.jdbcTemplate);

        var userDao = new PostgresUserDao(this.jdbcTemplate);
        var accountDao = new PostgresAccountDao(this.jdbcTemplate);

        User owner = userDao.createUser(new User(
                null,
                "ben-owner-" + TestFactory.uniqueSuffix() + "@test.fincare.local",
                "Hash",
                "Anton",
                "Kovac",
                User.Role.CUSTOMER,
                User.Status.ACTIVE
        ));
        User recipientOwner = userDao.createUser(new User(
                null,
                "ben-recipient-" + TestFactory.uniqueSuffix() + "@test.fincare.local",
                "Hash",
                "Elena",
                "Novak",
                User.Role.CUSTOMER,
                User.Status.ACTIVE
        ));

        Account firstAccount = accountDao.createAccount(new Account(
                null,
                recipientOwner.id(),
                "SK-BEN-" + TestFactory.uniqueSuffix(),
                Account.Currency.EUR,
                new BigDecimal("100.00"),
                Account.Status.ACTIVE
        ));
        Account secondAccount = accountDao.createAccount(new Account(
                null,
                recipientOwner.id(),
                "SK-BEN-" + TestFactory.uniqueSuffix(),
                Account.Currency.USD,
                new BigDecimal("200.00"),
                Account.Status.ACTIVE
        ));

        this.testUserId = owner.id();
        this.recipientAccountId = firstAccount.id();
        this.secondRecipientAccountId = secondAccount.id();
    }

    @AfterEach
    void tearDown() {
        this.jdbcTemplate.update(
                "DELETE FROM beneficiaries WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@test.fincare.local') OR recipient_account_id = ?",
                this.recipientAccountId
        );
        this.jdbcTemplate.update(
                "DELETE FROM accounts WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@test.fincare.local')"
        );
        this.jdbcTemplate.update("DELETE FROM users WHERE email LIKE '%@test.fincare.local'");
    }
}
