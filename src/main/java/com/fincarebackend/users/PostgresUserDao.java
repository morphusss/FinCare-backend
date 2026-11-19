package com.fincarebackend.users;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.sql.Statement;
import java.util.Collections;
import java.util.List;

public class PostgresUserDao implements UserDao {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<User> rowMapper = (rs, rowNum) -> User.fromResultSet(rs, "");

    public PostgresUserDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public User create(User user) throws NotFoundException, BadRequestException {
        if (user == null)
            throw new BadRequestException("User cannot be null");

        if (isUserWithEmailAlreadyExist(user.email())) {
            throw new BadRequestException("User with email already exists");
        }

        var sqlQuerry = """
                INSERT INTO users
                (email, password_hash, first_name, last_name, role, status)
                VALUES
                (?, ?, ?, ?, ?, ?)
                """;

        var key = new GeneratedKeyHolder();

        this.jdbcTemplate.update(conn -> {
            var prepStatement = conn.prepareStatement(sqlQuerry, Statement.RETURN_GENERATED_KEYS);
            prepStatement.setString(1, user.email());
            prepStatement.setString(2, user.passwordHash());
            prepStatement.setString(3, user.firstName());
            prepStatement.setString(4, user.lastName());
            prepStatement.setString(5, user.role().toString());
            prepStatement.setString(6, user.status().toString());
            return prepStatement;
        }, key);

        Number id = (Number) key.getKeys().get("id");
        Long userId = id.longValue();
        return this.findById(userId);
    }

    private boolean isUserWithEmailAlreadyExist(String email) {
        Integer count = this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email);
        return count != null && count > 0;
    }

    @Override
    public User update(User user) throws NotFoundException, BadRequestException {
        if (user == null)
            throw new BadRequestException("User cannot be null");

        if (user.id() == null || user.id().equals(0L))
            throw new BadRequestException("User must have id");

        if (!user.status().toString().equals("ACTIVE") ||
                !findById(user.id()).status().toString().equals("ACTIVE"))
            throw new BadRequestException("User must be active");


        var sqlQuery = """
                UPDATE users
                SET email = ?, password_hash = ?, first_name = ?, last_name = ?,
                role = ?, status = ?
                WHERE id = ?
                """;

        this.jdbcTemplate.update(
                sqlQuery,
                user.email(),
                user.passwordHash(),
                user.firstName(),
                user.lastName(),
                user.role().toString(),
                user.status().toString(),
                user.id()
        );

        return findById(user.id());
    }

    @Override
    public User findById(Long id) throws NotFoundException {
        var sqlQuerry = """
                SELECT id, email, password_hash,
                first_name, last_name, role, status, created_at
                FROM users
                WHERE id = ?
                """;

        try {
            return this.jdbcTemplate.queryForObject(sqlQuerry, rowMapper, id);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("User with id " + id + " not found");
        }
    }

    @Override
    public User findByEmail(String email) throws NotFoundException {
        var sqlQuerry = """
                SELECT id, email, password_hash,
                first_name, last_name, role, status, created_at
                FROM users
                WHERE email = ?
                """;

        try {
            return this.jdbcTemplate.queryForObject(sqlQuerry, rowMapper, email);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("User with email " + email + " not found");
        }
    }

    @Override
    public List<User> findAll() {
        var sqlQuerry = """
                SELECT id, email, password_hash,
                first_name, last_name, role, status, created_at
                FROM users
                """;

        return Collections.unmodifiableList(this.jdbcTemplate.query(sqlQuerry, rowMapper));
    }

    @Override
    public void deactivate(Long id) {
        this.jdbcTemplate.update("UPDATE users SET status = 'SUSPENDED' WHERE id = ?", id);
    }

    @Override
    public User activate(Long id) throws NotFoundException {
        this.jdbcTemplate.update("UPDATE users SET status = 'ACTIVE' WHERE id = ?", id);
        return findById(id);
    }
}
