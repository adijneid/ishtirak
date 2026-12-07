package org.example.ishtirak.server.billing;

/**
 * Receives the progress of a billing run while it is executing, so a caller (the gRPC streaming
 * service) can show it live. It is called on the thread that runs the billing transaction; an
 * exception thrown by the listener aborts the run and rolls the transaction back.
 */
@FunctionalInterface
public interface BillingProgressListener {
    /** A listener that ignores the progress (used by the REST endpoint). */
    BillingProgressListener NONE = (processed, total, subscriber) -> { };

    /**
     * Called once for every subscription of the month, just before it is handled.
     *
     * @param processed  position of this subscription in the run, starting at 1
     * @param total      number of subscriptions active in the month
     * @param subscriber full name of the subscriber being handled
     */
    void onProgress(int processed, int total, String subscriber);
}
