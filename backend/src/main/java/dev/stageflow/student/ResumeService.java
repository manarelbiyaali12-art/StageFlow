package dev.stageflow.student;

import java.util.List;
import dev.stageflow.ai.NlpClient;

import dev.stageflow.shared.exception.BusinessRuleException;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.student.StudentDtos.ResumeDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ResumeService {

    private static final int MAX_RESUMES = 5;

    private final StudentProfileLoader loader;
    private final ResumeRepository repository;
    private final FileStorageService storage;
    private final ResumeTextExtractor extractor;
    private final NlpClient nlp;

    public ResumeService(StudentProfileLoader loader, ResumeRepository repository, FileStorageService storage, ResumeTextExtractor extractor, NlpClient nlp) {
        this.loader = loader;
        this.repository = repository;
        this.storage = storage;
        this.extractor = extractor;
        this.nlp = nlp;
    }

    @Transactional(readOnly = true)
    public List<ResumeDto> list(Long userId) {
        return repository.findByProfileIdOrderByUploadedAtDesc(loader.basic(userId).getId()).stream().map(ResumeDto::from).toList();
    }

    @Transactional
    public ResumeDto upload(Long userId, String label, MultipartFile file) {
        StudentProfile p = loader.basic(userId);
        if (repository.countByProfileId(p.getId()) >= MAX_RESUMES) {
            throw new BusinessRuleException("too-many-resumes", "You can keep at most 5 resumes. Delete one first.");
        }
        String key = storage.storePdf(file);
        String original = sanitizeName(file.getOriginalFilename());
        String safeLabel = label == null || label.isBlank() ? original.replaceAll("\\.pdf$", "") : label.trim();
        Resume resume = new Resume(p, safeLabel.substring(0, Math.min(80, safeLabel.length())), original, key, file.getSize());
        byte[] stored = readStoredBytes(key); // already passed mandatory scanner when OCR is enabled
        var extraction = extractor.extract(stored);
        if (nlp.ocrEnabled() && extraction.status() != Resume.TextStatus.FAILED
                && (extraction.text() == null || extraction.text().length() < 40)) {
            int localLength = extraction.text() == null ? 0 : extraction.text().length();
            extraction = nlp.extract(stored).filter(d -> d.text() != null && !d.text().isBlank() && d.text().length() > localLength)
                    .map(d -> new ResumeTextExtractor.Result(Resume.TextStatus.EXTRACTED,
                            d.text().substring(0, Math.min(ResumeTextExtractor.MAX_CHARS, d.text().length())).replace('\u0000', ' ')))
                    .orElse(extraction);
        }
        resume.setExtraction(extraction);
        return ResumeDto.from(repository.save(resume));
    }

    private byte[] readStoredBytes(String key) {
        try (var in = storage.load(key).getInputStream()) {
            return in.readNBytes((int) FileStorageService.MAX_BYTES);
        } catch (java.io.IOException e) {
            return new byte[0]; // extraction then reports FAILED; the stored file is unaffected
        }
    }

    @Transactional
    public void delete(Long userId, Long resumeId) {
        Resume r = owned(userId, resumeId);
        repository.delete(r);
        storage.deleteAfterCommit(r.getStorageKey()); // applications keep their own copy
    }

    @Transactional(readOnly = true)
    public Resume owned(Long userId, Long resumeId) {
        return repository.findByIdAndProfileId(resumeId, loader.basic(userId).getId())
                .orElseThrow(() -> new NotFoundException("Resume not found."));
    }

    static String sanitizeName(String name) {
        String base = name == null ? "resume.pdf" : name.replaceAll("[\\\\/]", "_").replaceAll("[^\\w .()-]", "");
        if (base.isBlank()) base = "resume.pdf";
        if (!base.toLowerCase().endsWith(".pdf")) base += ".pdf";
        return base.length() > 200 ? base.substring(base.length() - 200) : base;
    }
}
