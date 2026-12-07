package org.example.ishtirak.server.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Spring Data repository for AppUser (app_user table), used by login, the token check of every call and user management. */
public interface AppUserRepository extends JpaRepository<AppUser, Integer> {
    /**
     * Finds a user by login name (exact match).
     *
     * @param username the login name
     * @return the user, or empty if no user has this name
     */
    Optional<AppUser> findByUsername(String username);

    /**
     * Checks whether a login name is taken.
     *
     * @param username the login name
     * @return true if a user has this name
     */
    boolean existsByUsername(String username);

    /**
     * Every user, administrators first, then by name (Users screen).
     *
     * @return all users in that order
     */
    List<AppUser> findAllByOrderByRoleAscFullNameAsc();
}
