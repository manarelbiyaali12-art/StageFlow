package dev.stageflow.student;

import java.io.IOException;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Resumes uploaded before 1.1.0 (or by the demo seeder) have no extracted text yet (text_status IS NULL).
 * This job processes them in small batches, one short transaction per file.
 */
@Component
public class ResumeTextBackfill {

    private final ResumeRepository resumes;
    private final FileStorageService storage;
    private final ResumeTextExtractor extractor;
    private final TransactionTemplate tx;

    public ResumeTextBackfill(ResumeRepository resumes, FileStorageService storage, ResumeTextExtractor extractor, TransactionTemplate tx) {
        this.resumes = resumes;
        this.storage = storage;
        this.extractor = extractor;
        this.tx = tx;
    }

    @Scheduled(initialDelayString = "PT30S", fixedDelayString = "PT10M")
    public int run() {
        List<Long> ids = resumes.findIdsWithoutTextStatus(PageRequest.of(0, 50));
        for (Long id : ids) {
            tx.executeWithoutResult(status -> resumes.findById(id).ifPresent(r -> {
                try {
                    r.setExtraction(extractor.extract(storage.load(r.getStorageKey()).getContentAsByteArray()));
                } catch (IOException | RuntimeException e) {
                    r.setExtraction(new ResumeTextExtractor.Result(Resume.TextStatus.FAILED, null));
                }
            }));
        }
        return ids.size();
    }
}
