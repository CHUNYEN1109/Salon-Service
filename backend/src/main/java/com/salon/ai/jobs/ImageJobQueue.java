package com.salon.ai.jobs;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Claims preview-image jobs from {@code generated_image}. Deliberately cross-tenant: the worker serves
 * every salon, so this is native SQL with no salon filter; it returns the job's salon so the worker
 * can bind that tenant before touching anything else. {@code FOR UPDATE SKIP LOCKED} lets several
 * workers run without taking the same job.
 */
@Component
class ImageJobQueue {

    private final JdbcTemplate jdbc;

    ImageJobQueue(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    record ClaimedJob(UUID jobId, UUID salonId) {
    }

    /** Marks the next due job RUNNING (counting the attempt) and returns it. */
    @Transactional
    public Optional<ClaimedJob> claimNext() {
        List<ClaimedJob> claimed = jdbc.query("""
            UPDATE generated_image SET status = 'RUNNING', attempts = attempts + 1
            WHERE id = (
                SELECT id FROM generated_image
                WHERE status = 'QUEUED' AND run_after <= now()
                ORDER BY run_after
                LIMIT 1
                FOR UPDATE SKIP LOCKED)
            RETURNING id, salon_id""",
            (rs, i) -> new ClaimedJob(rs.getObject("id", UUID.class), rs.getObject("salon_id", UUID.class)));
        return claimed.stream().findFirst();
    }
}
