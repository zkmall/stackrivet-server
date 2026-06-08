package com.stackrivet.task.instance.maintenance;

import com.stackrivet.task.instance.mapper.TaskInstanceMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.LocalDateTime;

/**
 * Periodically marks active tasks whose {@code timeoutAt} has passed as TIMEOUT, across all
 * tenants. Without this, {@code timeoutSeconds} only ever wrote {@code timeoutAt} and nothing
 * acted on it — a timed-out task stayed PENDING/RUNNING forever. Registered (and scheduling
 * enabled) by {@link TaskMaintenanceConfig}; interval is {@code stackrivet.task.timeout-sweep-ms}.
 *
 * <p>This is the DB-level deadline (it flips the status); it does not interrupt a handler thread
 * already running — a hard stop would need Future-based execution + interrupt, a separate change.
 */
public class TaskTimeoutSweeper {

    private static final Logger log = LoggerFactory.getLogger(TaskTimeoutSweeper.class);

    /** Rows flipped per UPDATE — keeps each batch a short transaction holding few row locks. */
    static final int BATCH_SIZE = 500;

    /** Safety cap on batches per tick (≤ 250k rows); a larger backlog drains over the next ticks. */
    static final int MAX_BATCHES_PER_TICK = 500;

    private final TaskInstanceMapper mapper;

    public TaskTimeoutSweeper(TaskInstanceMapper mapper) {
        this.mapper = mapper;
    }

    @Scheduled(
            fixedDelayString = "${stackrivet.task.timeout-sweep-ms:60000}",
            initialDelayString = "${stackrivet.task.timeout-sweep-initial-ms:60000}")
    public void sweep() {
        try {
            int totalMarked = 0;
            int batches = 0;
            int marked;
            // Drain in bounded batches: each call is its own short transaction, so a large backlog
            // never locks the whole table in one giant UPDATE. Stop when a batch comes back short
            // (backlog drained) or the per-tick cap is hit (the rest waits for the next tick).
            do {
                marked = mapper.markExpiredBatchAcrossTenants(LocalDateTime.now(), BATCH_SIZE);
                totalMarked += marked;
                batches++;
            } while (marked == BATCH_SIZE && batches < MAX_BATCHES_PER_TICK);

            if (totalMarked > 0) {
                log.info("Task timeout sweep marked {} expired task(s) as TIMEOUT in {} batch(es)",
                        totalMarked, batches);
            }
        } catch (RuntimeException ex) {
            // A sweep failure must never crash the scheduler thread; log and try again next tick.
            log.warn("Task timeout sweep failed: {}", ex.getMessage());
        }
    }
}
