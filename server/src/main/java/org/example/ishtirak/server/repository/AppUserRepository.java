package org.example.ishtirak.server.repository;

import org.example.ishtirak.server.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Spring Data repository for AppUser (app_user table), used by login, the AuthInterceptor and user management. */
public interface AppUserRepository extends JpaRepository<AppUser, Integer> {
    Optional<AppUser> findByUsername(String username);

    boolean existsByUsername(String username);

    /** Every user, administrators first, then by name (Users screen). */
    List<AppUser> findAllByOrderByRoleAscFullNameAsc();
}
