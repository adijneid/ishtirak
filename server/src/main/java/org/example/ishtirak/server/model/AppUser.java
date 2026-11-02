package org.example.ishtirak.server.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.example.ishtirak.common.model.Role;

/**
 * JPA entity for the app_user table: a person who can log in, either ADMIN or COLLECTOR.
 * Used by AuthService and the AuthInterceptor; the user who saves a reading or takes a payment is recorded.
 */
@Entity
@Table(name = "app_user")
@Getter
@Setter
public class AppUser {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Integer id;

    @Column(nullable = false, unique = true, length = 40)
    private String username;

    /** BCrypt hash; the plain password is never stored. */
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 80)
    private String fullName;

    /** ADMIN may call every service; COLLECTOR only those not marked @AdminOnly. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Role role = Role.COLLECTOR;

    /** false = account disabled: it cannot log in and its existing tokens are refused. */
    @Column(nullable = false)
    private boolean active = true;
}
