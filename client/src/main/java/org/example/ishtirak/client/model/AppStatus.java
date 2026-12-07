package org.example.ishtirak.client.model;

import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyIntegerWrapper;

import java.util.ArrayList;
import java.util.List;

/**
 * View-model of the status area of the main window: is a service call running (loading indicator),
 * and is the server unreachable (banner with a Retry button). The background-task helper updates it
 * and the main window binds its controls to it, so neither has to know the other.
 * It is only touched on the JavaFX Application Thread (from Task callbacks), so it needs no locking.
 */
public final class AppStatus {
    private static final ReadOnlyIntegerWrapper RUNNING_CALLS = new ReadOnlyIntegerWrapper(0);
    private static final BooleanBinding BUSY = RUNNING_CALLS.greaterThan(0);
    private static final ReadOnlyBooleanWrapper CONNECTION_LOST = new ReadOnlyBooleanWrapper(false);
    private static final List<Runnable> RETRY_ACTIONS = new ArrayList<>();

    /** Not instantiated: the class only has static members. */
    private AppStatus() {
    }

    /**
     * @return true while at least one service call is running
     */
    public static BooleanBinding busyProperty() {
        return BUSY;
    }

    /**
     * @return true while the server cannot be reached
     */
    public static ReadOnlyBooleanProperty connectionLostProperty() {
        return CONNECTION_LOST.getReadOnlyProperty();
    }

    /** A service call was started. */
    public static void callStarted() {
        RUNNING_CALLS.set(RUNNING_CALLS.get() + 1);
    }

    /** A service call ended, whatever its outcome. */
    public static void callFinished() {
        RUNNING_CALLS.set(Math.max(0, RUNNING_CALLS.get() - 1));
    }

    /**
     * A call failed because the server cannot be reached.
     *
     * @param retry how to repeat the call when the user presses Retry, or null if it cannot be repeated
     */
    public static void connectionLost(Runnable retry) {
        if (retry != null) {
            RETRY_ACTIONS.add(retry);
        }
        CONNECTION_LOST.set(true);
    }

    /** A call reached the server again. */
    public static void connectionRestored() {
        CONNECTION_LOST.set(false);
    }

    /** Repeats every call that failed for lack of connection, so the whole screen reloads. */
    public static void retry() {
        CONNECTION_LOST.set(false);
        List<Runnable> pending = new ArrayList<>(RETRY_ACTIONS);
        RETRY_ACTIONS.clear();
        pending.forEach(Runnable::run);
    }

    /** Drops the remembered calls, e.g. because another screen was opened. */
    public static void forgetRetries() {
        RETRY_ACTIONS.clear();
    }

    /** Back to the initial state when a session ends. */
    public static void reset() {
        RETRY_ACTIONS.clear();
        CONNECTION_LOST.set(false);
        RUNNING_CALLS.set(0);
    }
}
