package com.fincarebackend.audits;

import com.TestFactory;
import com.fincarebackend.BadRequestException;
import com.fincarebackend.users.PostgresUserDao;
import com.fincarebackend.users.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.jdbc.core.JdbcTemplate;

class PostgresAuditDaoTest extends AuditDaoTest {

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
        this.auditDao = new PostgresAuditDao(this.jdbcTemplate);

        var userDao = new PostgresUserDao(this.jdbcTemplate);
        User primaryUser = userDao.createUser(new User(
                null,
                "audit-user1-" + TestFactory.uniqueSuffix() + "@test.fincare.local",
                "Hash",
                "Anton",
                "Kovac",
                User.Role.CUSTOMER,
                User.Status.ACTIVE
        ));
        User otherUser = userDao.createUser(new User(
                null,
                "audit-user2-" + TestFactory.uniqueSuffix() + "@test.fincare.local",
                "Hash",
                "Elena",
                "Novak",
                User.Role.CUSTOMER,
                User.Status.ACTIVE
        ));

        this.testUserId = primaryUser.id();
        this.secondUserId = otherUser.id();
    }

    @AfterEach
    void tearDown() {
        this.jdbcTemplate.update(
                "DELETE FROM audit_logs WHERE user_id IN (?, ?) OR description LIKE 'AUDIT-%'",
                this.testUserId,
                this.secondUserId
        );
        this.jdbcTemplate.update("DELETE FROM users WHERE email LIKE '%@test.fincare.local'");
    }
}
