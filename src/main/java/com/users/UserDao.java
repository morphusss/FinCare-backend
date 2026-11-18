package com.users;

import com.BadRequestException;
import com.NotFoundException;

import java.util.List;

public interface UserDao {

    User create(User user) throws NotFoundException, BadRequestException;

    User update(User user) throws NotFoundException, BadRequestException;

    User findById(Long id) throws NotFoundException;

    User findByEmail(String email) throws NotFoundException;

    List<User> findAll();

    void deactivate(Long id);

    void froze(Long id);

    User activate(Long id) throws NotFoundException;
}
