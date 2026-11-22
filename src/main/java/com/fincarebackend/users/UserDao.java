package com.fincarebackend.users;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.NotFoundException;

import java.util.List;

public interface UserDao {

    User createUser(User user) throws BadRequestException;

    User updateUser(User user) throws NotFoundException, BadRequestException;

    User findById(Long id) throws NotFoundException;

    User findByEmail(String email) throws NotFoundException;

    List<User> findAll();

    void deactivate(Long id);

    User activate(Long id) throws NotFoundException;
}
