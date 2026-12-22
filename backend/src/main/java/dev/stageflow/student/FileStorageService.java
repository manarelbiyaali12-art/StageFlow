package dev.stageflow.student;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.UUID;

import dev.stageflow.config.StorageProperties;
import dev.stageflow.shared.exception.BadRequestException;
import dev.stageflow.shared.exception.NotFoundException;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.apache.pdfbox.Loader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.multipart.MultipartFile;

/**
 * Stores private files OUTSIDE any public/static folder, under random UUID names.
 * The original filename is only metadata: it never touches the filesystem path
 * (prevents path traversal such as "../../etc/passwd").
 */
@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);
    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};
    public static final long MAX_BYTES = 5L * 1024 * 1024;

    private final Path root;
    private final UploadScanService scanner;

    public FileStorageService(StorageProperties props, UploadScanService scanner) throws IOException {
        this.scanner = scanner;
        this.root = Path.of(props.root()).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    public String storePdf(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BadRequestException("empty-file", "The file is empty.");
        if (file.getSize() > MAX_BYTES) throw new BadRequestException("file-too-large", "The file exceeds the 5 MB limit.");
        final byte[] bytes;
        try (InputStream in = file.getInputStream()) {
            bytes = in.readNBytes((int) MAX_BYTES + 1);
        } catch (IOException e) {
            throw new BadRequestException("unreadable-file", "The file could not be read.");
        }
        if (bytes.length > MAX_BYTES) throw new BadRequestException("file-too-large", "The file exceeds the 5 MB limit.");
        if (!Arrays.equals(Arrays.copyOf(bytes, PDF_MAGIC.length), PDF_MAGIC)) {
            throw new BadRequestException("not-a-pdf", "Only PDF files are accepted.");
        }
        scanner.verify(bytes); // verify precisely the bytes that will be persisted
        try (var document = Loader.loadPDF(bytes)) {
            if (document.isEncrypted() || document.getNumberOfPages() < 1)
                throw new IOException("Encrypted or empty PDF");
        } catch (IOException | RuntimeException e) {
            throw new BadRequestException("invalid-pdf", "The PDF is invalid, encrypted or empty.");
        }
        String key = UUID.randomUUID().toString();
        try {
            Files.write(resolve(key), bytes, java.nio.file.StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new IllegalStateException("Could not store file", e);
        }
        cleanupOnRollback(key);
        return key;
    }

    public String storeBytes(byte[] content) {
        String key = UUID.randomUUID().toString();
        try {
            Files.write(resolve(key), content, java.nio.file.StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new IllegalStateException("Could not store file", e);
        }
        cleanupOnRollback(key);
        return key;
    }

    /** Immutable snapshot used when applying: later edits/deletes of the resume don't affect the application. */
    public String copy(String key) {
        String copyKey = UUID.randomUUID().toString();
        try {
            Files.copy(resolve(key), resolve(copyKey), StandardCopyOption.COPY_ATTRIBUTES);
        } catch (IOException e) {
            throw new NotFoundException("Resume file not found.");
        }
        cleanupOnRollback(copyKey);
        return copyKey;
    }

    public Resource load(String key) {
        Path path = resolve(key);
        if (!Files.exists(path)) throw new NotFoundException("File not found.");
        return new PathResource(path);
    }

    private void cleanupOnRollback(String key) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) delete(key);
                }
            });
        }
    }

    public void deleteAfterCommit(String key) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            delete(key);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { delete(key); }
        });
    }

    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException ignored) {
            log.warn("Private file deletion failed; operator cleanup required for key {}", key);
        }
    }

    private Path resolve(String key) {
        UUID.fromString(key); // only UUIDs are valid keys
        Path p = root.resolve(key + ".pdf").normalize();
        if (!p.startsWith(root)) throw new BadRequestException("invalid-key", "Invalid file key.");
        return p;
    }
}
