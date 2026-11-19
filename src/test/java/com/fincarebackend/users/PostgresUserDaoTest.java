package com.fincarebackend.users;

import com.TestFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.jdbc.core.JdbcTemplate;

public class PostgresUserDaoTest extends UserDaoTest{

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        var postgres = TestFactory.INSTANCE.getPostgres();

        var dataSource = new PGSimpleDataSource();
        dataSource.setUser(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());
        dataSource.setUrl(postgres.getJdbcUrl());
        dataSource.setStringType("unspecified");

        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.userDao = new PostgresUserDao(this.jdbcTemplate);
    }

    @AfterEach
    void tearDown() {
        this.jdbcTemplate.update("DELETE FROM users WHERE email LIKE '%@test.fincare.local'");
    }
}
