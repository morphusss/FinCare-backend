package com.fincarebackend.accounts;

import com.TestFactory;
import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import com.fincarebackend.users.PostgresUserDao;
import com.fincarebackend.users.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.jdbc.core.JdbcTemplate;

class PostgresAccountDaoTest extends AccountDaoTest {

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
        this.accountDao = new PostgresAccountDao(this.jdbcTemplate);

        var userDao = new PostgresUserDao(this.jdbcTemplate);
        User owner = userDao.create(new User(
                null,
                "account-owner-" + TestFactory.uniqueSuffix() + "@test.fincare.local",
                "Hash",
                "Anton",
                "Kovac",
                User.Role.CUSTOMER,
                User.Status.ACTIVE
        ));
        this.testUserId = owner.id();
    }

    @AfterEach
    void tearDown() {
        this.jdbcTemplate.update("DELETE FROM accounts WHERE account_number LIKE 'SK%'");
        this.jdbcTemplate.update("DELETE FROM users WHERE email LIKE '%@test.fincare.local'");
    }
}
