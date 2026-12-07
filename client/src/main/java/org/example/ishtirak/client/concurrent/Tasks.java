package org.example.ishtirak.client.concurrent;

import javafx.concurrent.Task;
import javafx.scene.Node;
import org.example.ishtirak.client.component.FormErrors;
import org.example.ishtirak.client.model.AppStatus;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Runs every service call off the JavaFX Application Thread. The UI thread never waits for the
 * network: it hands the blocking call to a thread pool as a javafx.concurrent.Task and gets the
 * result back in the Task's callbacks, which JavaFX runs on the UI thread again. While a call runs
 * the given controls are disabled and the loading indicator of the main window is shown.
 */
public final class Tasks {
    /**
     * The threads of the service calls. Four are enough because the calls only wait for the server
     * (I/O bound) and a screen starts at most two or three of them at once; the fixed size also caps
     * the connections one client opens. Daemon threads, so a call that is still waiting never keeps
     * the application alive after its window is closed.
     */
    private static final AtomicInteger THREAD_NUMBER = new AtomicInteger();
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(4, runnable -> {
        Thread thread = new Thread(runnable, "api-call-" + THREAD_NUMBER.incrementAndGet());
        thread.setDaemon(true);
        return thread;
    });

    /** Not used: the class only has static methods and is never instantiated. */
    private Tasks() {
    }

    /**
     * Background work that can report how far it is.
     *
     * @param <T> type of the result
     */
    @FunctionalInterface
    public interface ProgressWork<T> {
        /**
         * Does the work. Called once, on a pool thread.
         *
         * @param progress where the work reports its progress; safe to call from the background thread
         * @return the result handed to the success callback
         * @throws Exception any failure; it is shown to the user by {@link ErrorHandler}
         */
        T call(Progress progress) throws Exception;
    }

    /** Receives the progress of a {@link ProgressWork}. */
    @FunctionalInterface
    public interface Progress {
        /**
         * Reports how far the work is. Called by the work, from the background thread.
         *
         * @param done    units of work finished
         * @param total   units of work in total
         * @param message short text describing the current step
         */
        void update(long done, long total, String message);
    }

    /**
     * Runs a service call in the background. A failure of the call is not thrown to the caller: it is
     * shown by {@link ErrorHandler}. If the server could not be reached, the banner's Retry button
     * repeats the same call.
     *
     * @param work      the blocking call; runs on a pool thread
     * @param onSuccess receives the result on the JavaFX thread
     * @param form      form whose labels show a validation error of the server, or null
     * @param disable   controls to disable while the call runs
     * @param <T>       type of the result
     * @return the running task, e.g. to cancel it
     */
    public static <T> Task<T> run(Callable<T> work, Consumer<T> onSuccess, FormErrors form, Node... disable) {
        return start(progress -> work.call(), onSuccess, form, () -> run(work, onSuccess, form, disable), disable);
    }

    /**
     * Like {@link #run}, for long work that reports its progress: bind a ProgressBar to the returned
     * task's progressProperty and a Label to its messageProperty, and call cancel() on it to stop the
     * work (the pool thread is interrupted, which also cancels a gRPC call in flight).
     *
     * @param work      the blocking work; runs on a pool thread and reports through its argument
     * @param onSuccess receives the result on the JavaFX thread
     * @param form      form whose labels show a validation error of the server, or null
     * @param disable   controls to disable while the work runs
     * @param <T>       type of the result
     * @return the running task, to bind its progress and to cancel it
     */
    public static <T> Task<T> runWithProgress(ProgressWork<T> work, Consumer<T> onSuccess, FormErrors form,
                                              Node... disable) {
        // no automatic retry: the caller's progress bindings belong to this one task
        return start(work, onSuccess, form, null, disable);
    }

    /**
     * Wraps the work in a Task, disables the controls, shows the loading indicator and submits the
     * task to the thread pool. Used by {@link #run} and {@link #runWithProgress}. When the task ends
     * (success, failure or cancellation) the controls are enabled again on the JavaFX thread; a
     * failure goes to {@link ErrorHandler}.
     *
     * @param work      the blocking work; runs on a pool thread
     * @param onSuccess receives the result on the JavaFX thread
     * @param form      form whose messages are cleared on success and filled on a validation error, or null
     * @param retry     how to repeat the call once the server is reachable again, or null for no retry
     * @param disable   controls to disable while the work runs
     * @param <T>       type of the result
     * @return the task, already submitted to the pool
     */
    private static <T> Task<T> start(ProgressWork<T> work, Consumer<T> onSuccess, FormErrors form, Runnable retry,
                                     Node... disable) {
        Task<T> task = new Task<>() {
            /**
             * Runs the work on a pool thread and forwards its progress to the Task's properties.
             *
             * @return the result of the work
             * @throws Exception any failure of the work; JavaFX then calls the onFailed callback
             */
            @Override
            protected T call() throws Exception {
                // updateProgress/updateMessage are the thread-safe way for a Task to reach the UI
                return work.call((done, total, message) -> {
                    updateProgress(done, total);
                    updateMessage(message);
                });
            }
        };
        for (Node node : disable) {
            node.setDisable(true);
        }
        AppStatus.callStarted();
        Runnable finish = () -> {
            for (Node node : disable) {
                node.setDisable(false);
            }
            AppStatus.callFinished();
        };
        // the three callbacks below run on the JavaFX Application Thread
        task.setOnSucceeded(event -> {
            finish.run();
            if (form != null) {
                form.clear();
            }
            AppStatus.connectionRestored();
            onSuccess.accept(task.getValue());
        });
        task.setOnFailed(event -> {
            finish.run();
            ErrorHandler.handle(task.getException(), form, retry);
        });
        task.setOnCancelled(event -> finish.run());
        EXECUTOR.execute(task);
        return task;
    }
}
