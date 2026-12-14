package dev.gymmetry.repository;

import dev.gymmetry.domain.*;
import dev.gymmetry.enums.AccountStatus;
import dev.gymmetry.enums.Role;
import java.util.ArrayList;
import java.util.List;

/** Persistence contract for user data; services depend on this, not on JDBC. */
public interface UserRepository {
    void save(User u);
    void rename(String oldUsername, String newUsername);
    User findByUsername(String username);
    User findByPerson(Role role, int personId);
    List<User> findAll();
    void update(User u);
}
