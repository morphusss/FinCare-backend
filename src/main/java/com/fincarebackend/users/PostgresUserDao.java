package com.fincarebackend.users;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.Collections;
import java.util.List;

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

        if (isUserWithEmailAlreadyExist(user.email())) {
            throw new BadRequestException("User with email already exists");
        }

        var sqlQuerry = """
                INSERT INTO users
                (email, password_hash, first_name, last_name, role, status)
                VALUES
                (?, ?, ?, ?, ?, ?)
                RETURNING *
                """;

        return this.jdbcTemplate.queryForObject(
                sqlQuerry,
                rowMapper,
                user.email(),
                user.passwordHash(),
                user.firstName(),
                user.lastName(),
                String.valueOf(user.role()),
                String.valueOf(user.status())
        );
    }

    private boolean isUserWithEmailAlreadyExist(String email) {
        Integer count = this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email);
        return count != null && count > 0;
    }

    @Override
    public User updateUser(User user) throws NotFoundException, BadRequestException {
        if (user == null)
            throw new BadRequestException("User cannot be null");

        if (user.id() == null || user.id().equals(0L))
            throw new BadRequestException("User must have id");

        if (user.status() == null || !user.status().toString().equals("ACTIVE") ||
                !findById(user.id()).status().toString().equals("ACTIVE"))
            throw new BadRequestException("User must be active");


        var sqlQuery = """
                UPDATE users
                SET email = ?, password_hash = ?, first_name = ?, last_name = ?,
                role = ?, status = ?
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
