package org.example.ishtirak.server.controller;

import org.example.ishtirak.server.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import static org.junit.jupiter.api.Assertions.*;

/** User management (admin) and changing one's own password (everyone). */
class UserIntegrationTest extends IntegrationTestBase {

    private String newUserJson(String username, String fullName, String role, String password) {
        return "{\"username\":\"" + username + "\",\"fullName\":\"" + fullName + "\",\"role\":\"" + role
                + "\",\"password\":\"" + password + "\"}";
    }

    private String updateJson(String fullName, String role, boolean active) {
        return "{\"fullName\":\"" + fullName + "\",\"role\":\"" + role + "\",\"active\":" + active + "}";
    }

    @Test
    void listsUsersAdminsFirstWithoutPasswordHashes() {
        Response r = get("/api/users", adminToken);
        assertEquals(200, r.status());
        assertEquals(3, r.body().size());
        assertEquals("ADMIN", r.body().get(0).get("role").asString());
        for (JsonNode user : r.body()) {
            assertFalse(user.has("passwordHash"), "the hash must never leave the server");
            assertFalse(user.has("password"));
        }
    }

    @Test
    void adminCreatesACollectorWhoCanThenLogIn() {
        Response r = post("/api/users", adminToken, newUserJson("rami", "Rami Collector", "COLLECTOR", "secret77"));
        assertEquals(201, r.status(), () -> r.body().toString());
        assertEquals("rami", r.body().get("username").asString());
        assertTrue(r.body().get("active").asBoolean());

        // stored as a BCrypt hash, never in plain text
        String hash = jdbc.queryForObject("SELECT password_hash FROM app_user WHERE username = 'rami'", String.class);
        assertTrue(hash.startsWith("$2"));
        assertNotEquals("secret77", hash);

        Response login = post("/api/auth/login", null, "{\"username\":\"rami\",\"password\":\"secret77\"}");
        assertEquals(200, login.status());
        assertEquals("COLLECTOR", login.body().get("role").asString());
    }

    @Test
    void usernameMustBeUniqueAndWellFormed() {
        assertError(post("/api/users", adminToken, newUserJson("collector", "Other", "COLLECTOR", "secret77")),
                409, "DUPLICATE_USERNAME");

        Response bad = post("/api/users", adminToken, newUserJson("Bad Name!", "", "COLLECTOR", "123"));
        assertError(bad, 400, "VALIDATION_ERROR");
        // username format, blank full name, password too short
        assertEquals(3, bad.body().get("fieldErrors").size());

        assertError(post("/api/users", adminToken, "{\"username\":\"nadia\",\"fullName\":\"Nadia\",\"password\":\"secret77\"}"),
                400, "VALIDATION_ERROR");   // role missing
    }

    @Test
    void disablingAUserLocksThemOutImmediately() {
        int collectorId = userId("collector");
        Response r = put("/api/users/" + collectorId, adminToken, updateJson("Field Collector", "COLLECTOR", false));
        assertEquals(200, r.status(), () -> r.body().toString());
        assertFalse(r.body().get("active").asBoolean());

        // the token issued before is refused, and a new login too
        assertError(get("/api/subscribers", collectorToken), 403, "ACCOUNT_DISABLED");
        assertError(post("/api/auth/login", null, "{\"username\":\"collector\",\"password\":\"collector123\"}"),
                403, "ACCOUNT_DISABLED");

        // enabling again restores access
        assertEquals(200, put("/api/users/" + collectorId, adminToken, updateJson("Field Collector", "COLLECTOR", true)).status());
        assertEquals(200, get("/api/subscribers", collectorToken).status());
    }

    @Test
    void promotingACollectorGivesAdminAccessAtOnce() {
        assertError(get("/api/tariffs", collectorToken), 403, "FORBIDDEN");
        Response r = put("/api/users/" + userId("collector"), adminToken, updateJson("Head Collector", "ADMIN", true));
        assertEquals(200, r.status());
        assertEquals("Head Collector", r.body().get("fullName").asString());
        // the role is re-read on every call, so the same token now has admin rights
        assertEquals(200, get("/api/tariffs", collectorToken).status());
    }

    @Test
    void adminCannotDemoteOrDisableThemselves() {
        int adminId = userId("admin");
        assertError(put("/api/users/" + adminId, adminToken, updateJson("Operator Admin", "COLLECTOR", true)), 409, "OWN_ACCOUNT");
        assertError(put("/api/users/" + adminId, adminToken, updateJson("Operator Admin", "ADMIN", false)), 409, "OWN_ACCOUNT");
        // renaming oneself is allowed
        Response rename = put("/api/users/" + adminId, adminToken, updateJson("The Operator", "ADMIN", true));
        assertEquals(200, rename.status());
        assertEquals("The Operator", rename.body().get("fullName").asString());
    }

    @Test
    void unknownUserIs404() {
        assertError(put("/api/users/9999", adminToken, updateJson("X", "COLLECTOR", true)), 404, "NOT_FOUND");
        assertError(post("/api/users/9999/password", adminToken, "{\"newPassword\":\"secret77\"}"), 404, "NOT_FOUND");
    }

    @Test
    void adminResetsAForgottenPassword() {
        Response r = post("/api/users/" + userId("collector") + "/password", adminToken, "{\"newPassword\":\"fresh-pass\"}");
        assertEquals(204, r.status());
        assertError(post("/api/auth/login", null, "{\"username\":\"collector\",\"password\":\"collector123\"}"),
                401, "INVALID_CREDENTIALS");
        assertEquals(200, post("/api/auth/login", null, "{\"username\":\"collector\",\"password\":\"fresh-pass\"}").status());

        assertError(post("/api/users/" + userId("collector") + "/password", adminToken, "{\"newPassword\":\"123\"}"),
                400, "VALIDATION_ERROR");
    }

    @Test
    void userManagementIsAdminOnly() {
        assertError(get("/api/users", collectorToken), 403, "FORBIDDEN");
        assertError(post("/api/users", collectorToken, newUserJson("sneaky", "Sneaky", "ADMIN", "secret77")), 403, "FORBIDDEN");
        assertError(put("/api/users/" + userId("collector"), collectorToken, updateJson("Me", "ADMIN", true)), 403, "FORBIDDEN");
        assertError(post("/api/users/" + userId("admin") + "/password", collectorToken, "{\"newPassword\":\"secret77\"}"),
                403, "FORBIDDEN");
        assertError(get("/api/users", null), 401, "UNAUTHORIZED");
    }

    @Test
    void anyUserChangesTheirOwnPassword() {
        Response r = post("/api/auth/password", collectorToken,
                "{\"currentPassword\":\"collector123\",\"newPassword\":\"my-new-pass\"}");
        assertEquals(204, r.status());
        assertError(post("/api/auth/login", null, "{\"username\":\"collector\",\"password\":\"collector123\"}"),
                401, "INVALID_CREDENTIALS");
        assertEquals(200, post("/api/auth/login", null, "{\"username\":\"collector\",\"password\":\"my-new-pass\"}").status());
    }

    @Test
    void changingOwnPasswordChecksTheCurrentOne() {
        Response wrong = post("/api/auth/password", adminToken, "{\"currentPassword\":\"nope\",\"newPassword\":\"whatever1\"}");
        assertError(wrong, 400, "VALIDATION_ERROR");
        assertEquals("currentPassword", wrong.body().get("fieldErrors").get(0).get("field").asString());

        Response same = post("/api/auth/password", adminToken, "{\"currentPassword\":\"admin123\",\"newPassword\":\"admin123\"}");
        assertError(same, 400, "VALIDATION_ERROR");
        assertEquals("newPassword", same.body().get("fieldErrors").get(0).get("field").asString());

        assertError(post("/api/auth/password", adminToken, "{\"currentPassword\":\"admin123\",\"newPassword\":\"123\"}"),
                400, "VALIDATION_ERROR");
        assertError(post("/api/auth/password", null, "{\"currentPassword\":\"admin123\",\"newPassword\":\"whatever1\"}"),
                401, "UNAUTHORIZED");
        // nothing changed: the old password still works
        assertEquals(200, post("/api/auth/login", null, "{\"username\":\"admin\",\"password\":\"admin123\"}").status());
    }
}
