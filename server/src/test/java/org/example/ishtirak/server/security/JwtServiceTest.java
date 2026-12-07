package org.example.ishtirak.server.security;

import org.example.ishtirak.common.user.Role;
import org.example.ishtirak.server.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Unit test of the JWT service: no Spring context, no database. */
class JwtServiceTest {
    private static final String SECRET = "unit-test-secret-of-at-least-32-characters";

    private final JwtService jwt = new JwtService(SECRET, 1);

    @Test
    void aTokenIsAThreePartJwtThatGivesBackItsUser() {
        String token = jwt.createToken(7, "collector", Role.COLLECTOR);

        assertEquals(3, token.split("\\.").length, "header.payload.signature");
        assertEquals(new SessionUser(7, "collector", Role.COLLECTOR), jwt.verify(token));
    }

    @Test
    void anExpiredTokenIsRefusedWithItsOwnCode() {
        String expired = new JwtService(SECRET, -1).createToken(7, "collector", Role.COLLECTOR);

        UnauthorizedException error = assertThrows(UnauthorizedException.class, () -> jwt.verify(expired));
        assertEquals("TOKEN_EXPIRED", error.getCode());
    }

    @Test
    void aTamperedOrForeignTokenIsInvalid() {
        String token = jwt.createToken(1, "admin", Role.ADMIN);
        String tampered = token.substring(0, token.length() - 2) + "xx";
        String signedWithAnotherSecret = new JwtService("another-secret-of-at-least-32-characters!", 1)
                .createToken(1, "admin", Role.ADMIN);

        for (String bad : new String[]{tampered, signedWithAnotherSecret, "garbage", ""}) {
            UnauthorizedException error = assertThrows(UnauthorizedException.class, () -> jwt.verify(bad));
            assertEquals("INVALID_TOKEN", error.getCode());
        }
    }

    @Test
    void theRoleOfATokenCannotBeChangedWithoutBreakingTheSignature() {
        String token = jwt.createToken(7, "collector", Role.COLLECTOR);
        String[] parts = token.split("\\.");
        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                new String(java.util.Base64.getUrlDecoder().decode(parts[1])).replace("COLLECTOR", "ADMIN").getBytes());

        assertThrows(UnauthorizedException.class, () -> jwt.verify(parts[0] + "." + forgedPayload + "." + parts[2]));
    }

    @Test
    void aSecretTooShortForHs256IsRefusedAtStartup() {
        assertThrows(IllegalStateException.class, () -> new JwtService("short", 1));
    }
}
