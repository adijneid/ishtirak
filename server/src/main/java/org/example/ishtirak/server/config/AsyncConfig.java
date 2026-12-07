package org.example.ishtirak.server.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * The thread pool of the backend's concurrent work: ReportService runs the independent queries of a
 * report on it in parallel (CompletableFuture) instead of one after the other.
 * <p>
 * Sizing. The work is I/O bound (each task is one SQL query waiting for PostgreSQL), so the limit is
 * not the number of CPU cores but the number of database connections: HikariCP gives the application
 * 10 by default.
 * <ul>
 *   <li>core 4: two dashboards can load at the same time (two queries each) without queueing;</li>
 *   <li>max 6: with the queue full the pool may grow, but it never takes more than 6 of the 10
 *       connections, so the request threads handling other users always find a free one;</li>
 *   <li>queue 50: short bursts wait their turn instead of creating threads;</li>
 *   <li>CallerRunsPolicy: if even the queue is full the calling request thread runs the query itself.
 *       The request gets slower (back-pressure) but is never rejected with an error.</li>
 * </ul>
 */
@Configuration
public class AsyncConfig {

    /**
     * @return the executor used for the parallel queries of the reports (threads named "report-N")
     */
    @Bean
    public ThreadPoolTaskExecutor reportExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(6);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("report-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        // on shutdown let the queries that are running finish before the database pool is closed
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        return executor;
    }
}
