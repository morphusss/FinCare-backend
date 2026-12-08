package com.fincarebackend.users;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;

@Repository
public class PostgresUserDao implements UserDao {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<User> rowMapper = (rs, rowNum) -> User.fromResultSet(rs, "");

    public PostgresUserDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public User createUser(User user) throws BadRequestException {
        if (user == null)
            throw new BadRequestException("User cannot be null");

        if (isThisEmailAlreadyExists(user.email(), -1L))
            throw new BadRequestException("User with this email already exists");

        var sqlQuery = """
                INSERT INTO users
                (email, password_hash, first_name, last_name, role, status)
                VALUES
                (?, ?, ?, ?, CAST(? AS user_role), CAST(? AS user_status))
                RETURNING *
                """;

        return this.jdbcTemplate.queryForObject(
                sqlQuery,
                rowMapper,
                user.email(),
                user.passwordHash(),
                user.firstName(),
                user.lastName(),
                String.valueOf(user.role()),
                String.valueOf(user.status())
        );
    }

    @Override
    public User updateUser(User user) throws NotFoundException, BadRequestException {
        if (user == null)
            throw new BadRequestException("User cannot be null");

        if (user.id() == null || user.id().equals(0L))
            throw new BadRequestException("User must have id");

        if (user.status() != User.Status.ACTIVE ||
                findById(user.id()).status() != User.Status.ACTIVE)
            throw new BadRequestException("User must be active");

        if (isThisEmailAlreadyExists(user.email(), user.id()))
            throw new BadRequestException("User with this email already exists");

        var sqlQuery = """
                UPDATE users
                SET email = ?, password_hash = ?, first_name = ?, last_name = ?,
                role = CAST(? AS user_role), status = CAST(? AS user_status)
                WHERE id = ?
                RETURNING *
                """;

        return this.jdbcTemplate.queryForObject(
                sqlQuery,
                rowMapper,
                user.email(),
                user.passwordHash(),
                user.firstName(),
                user.lastName(),
                String.valueOf(user.role()),
                String.valueOf(user.status()),
                user.id()
        );
    }

    private boolean isThisEmailAlreadyExists(String newEmail, Long userId) {
        return Boolean.TRUE.equals(this.jdbcTemplate.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM users WHERE LOWER(email) = LOWER(?) AND id <> ?)",
                Boolean.class,
                newEmail,
                userId
        ));
    }

    @Override
    public User findById(Long id) throws NotFoundException {
        try {
            return this.jdbcTemplate.queryForObject("SELECT * FROM users WHERE id = ?", rowMapper, id);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("User with id " + id + " not found");
        }
    }

    @Override
    public User findByEmail(String email) throws NotFoundException {
        try {
            return this.jdbcTemplate.queryForObject("SELECT * FROM users WHERE email = ? ", rowMapper, email);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("User with email " + email + " not found");
        }
    }

    @Override
    public List<User> findAll() {
        return Collections.unmodifiableList(this.jdbcTemplate.query("SELECT * FROM users", rowMapper));
    }

    @Override
    public void deactivate(Long id) {
        this.jdbcTemplate.update("UPDATE users SET status = 'SUSPENDED' WHERE id = ?", id);
    }

    @Override
    public User activate(Long id) throws NotFoundException {
        try {
            return this.jdbcTemplate.queryForObject("UPDATE users SET status = 'ACTIVE' WHERE id = ? RETURNING *",
                    rowMapper,
                    id);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("User with id " + id + " not found");
        }
    }
}
