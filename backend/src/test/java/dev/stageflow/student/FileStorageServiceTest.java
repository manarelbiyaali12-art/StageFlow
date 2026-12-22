package dev.stageflow.student;

import dev.stageflow.config.StorageProperties;
import dev.stageflow.shared.exception.BadRequestException;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class FileStorageServiceTest {
    @TempDir Path root;
    private byte[] pdf() throws Exception {
        try (var doc = new PDDocument(); var out = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage()); doc.save(out); return out.toByteArray();
        }
    }
    private FileStorageService service() throws Exception {
        StorageProperties props = new StorageProperties(root.toString());
        return new FileStorageService(props, mock(UploadScanService.class));
    }
    @Test void rejectsFakePdfDespiteMagicBytes() throws Exception {
        var storage = service();
        assertThatThrownBy(() -> storage.storePdf(new MockMultipartFile("file", "cv.pdf", "application/pdf", "%PDF-1.4 fake".getBytes())))
                .isInstanceOf(BadRequestException.class);
        try (var entries = java.nio.file.Files.list(root)) { assertThat(entries.count()).isZero(); }
    }
    @Test void cleansNewFileOnRollbackAndDefersExistingDeletionUntilCommit() throws Exception {
        var storage = service();
        TransactionSynchronizationManager.initSynchronization();
        try {
            String key = storage.storePdf(new MockMultipartFile("file", "cv.pdf", "application/pdf", pdf()));
            assertThat(storage.load(key).exists()).isTrue();
            for (var sync : TransactionSynchronizationManager.getSynchronizations()) sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            assertThat(java.nio.file.Files.exists(root.resolve(key + ".pdf"))).isFalse();
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
        String key = storage.storeBytes(pdf());
        TransactionSynchronizationManager.initSynchronization();
        try {
            storage.deleteAfterCommit(key);
            assertThat(storage.load(key).exists()).isTrue();
            for (var sync : TransactionSynchronizationManager.getSynchronizations()) sync.afterCommit();
            assertThat(java.nio.file.Files.exists(root.resolve(key + ".pdf"))).isFalse();
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
    }
}
