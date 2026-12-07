package org.example.ishtirak.client.session;

import org.example.ishtirak.common.auth.LoginResponse;

import java.time.YearMonth;

/** Who is logged in (token, role, name) and the billing month every view reuses. */
public final class SessionContext {
    private static String token;
    private static String role;
    private static String fullName;
    private static String username;
    private static YearMonth selectedMonth = YearMonth.now();

    /** Not instantiated: the class only has static members. */
    private SessionContext() {
    }

    /**
     * Opens the session after a successful login: keeps the token, the role and the names of the user.
     *
     * @param login the server's answer to the login call
     */
    public static void start(LoginResponse login) {
        token = login.token();
        role = login.role();
        fullName = login.fullName();
        username = login.username();
    }

    /** Ends the session: forgets the token and the user. The selected month is kept. */
    public static void clear() {
        token = null;
        role = null;
        fullName = null;
        username = null;
    }

    /**
     * Gives the token that ApiClient and GrpcClient send with every call.
     *
     * @return the signed token of the logged-in user, or null when nobody is logged in
     */
    public static String getToken() {
        return token;
    }

    /**
     * Gives the role of the logged-in user.
     *
     * @return "ADMIN" or "COLLECTOR", or null when nobody is logged in
     */
    public static String getRole() {
        return role;
    }

    /**
     * @return true between a successful login and the end of the session
     */
    public static boolean isLoggedIn() {
        return token != null;
    }

    /**
     * Tells whether the administrator screens and actions are shown.
     *
     * @return true if the logged-in user has the role ADMIN; false for a collector or when nobody is logged in
     */
    public static boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    /**
     * Gives the name shown in the main window and printed on receipts.
     *
     * @return full name of the logged-in user, or null when nobody is logged in
     */
    public static String getFullName() {
        return fullName;
    }

    /**
     * Gives the login name of the user.
     *
     * @return username of the logged-in user, or null when nobody is logged in
     */
    public static String getUsername() {
        return username;
    }

    /**
     * Gives the billing month the views work on.
     *
     * @return the month chosen last; the current month until one is chosen. Never null
     */
    public static YearMonth getSelectedMonth() {
        return selectedMonth;
    }

    /**
     * Remembers the billing month chosen in a view, so the next view opens on the same month.
     *
     * @param month the chosen month; null is ignored
     */
    public static void setSelectedMonth(YearMonth month) {
        if (month != null) {
            selectedMonth = month;
        }
    }
}
