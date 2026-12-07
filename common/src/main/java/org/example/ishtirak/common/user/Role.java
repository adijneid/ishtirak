package org.example.ishtirak.common.user;

/** Role of an app user; decides which services the user may call. */
public enum Role {
    /** Full access, including every service marked @PreAuthorize("hasRole('ADMIN')"). */
    ADMIN,
    /** Field user: enters readings, records payments and views zones, subscribers and invoices. */
    COLLECTOR
}
