package com.salon.ai.jobs;

import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Polls the preview-image queue and works through due jobs. Off in tests ({@code ai.image-jobs.enabled}). */
@Component
@ConditionalOnProperty(name = "ai.image-jobs.enabled", havingValue = "true", matchIfMissing = true)
class ImageJobWorker {

    private final ImageJobQueue queue;
    private final ImageJobProcessor processor;

    ImageJobWorker(ImageJobQueue queue, ImageJobProcessor processor) {
        this.queue = queue;
        this.processor = processor;
    }

    @Scheduled(fixedDelayString = "${ai.image-jobs.poll-interval:2s}")
    void drain() {
        for (int i = 0; i < 20; i++) {
            Optional<ImageJobQueue.ClaimedJob> job = queue.claimNext();
            if (job.isEmpty()) {
                return;
            }
            processor.process(job.get());
        }
    }
}
