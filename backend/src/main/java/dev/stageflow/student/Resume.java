package dev.stageflow.student;

import java.time.Instant;

import jakarta.persistence.*;

@Entity
@Table(name = "resumes")
public class Resume {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_profile_id")
    private StudentProfile profile;

    @Column(nullable = false, length = 80) private String label;
    @Column(name = "original_filename", nullable = false) private String originalFilename;
    @Column(name = "storage_key", nullable = false, unique = true, length = 36) private String storageKey;
    @Column(name = "size_bytes", nullable = false) private long sizeBytes;
    @Column(name = "uploaded_at", nullable = false) private Instant uploadedAt;
    /** Smart Match 2.0: plain text of the PDF (null until processed). Never shown to recruiters through this field. */
    @Column(name = "extracted_text", columnDefinition = "MEDIUMTEXT") private String extractedText;
    @Enumerated(EnumType.STRING) @Column(name = "text_status", length = 20) private TextStatus textStatus;

    public enum TextStatus { EXTRACTED, EMPTY, FAILED }

    protected Resume() { }

    public Resume(StudentProfile profile, String label, String originalFilename, String storageKey, long sizeBytes) {
        this.profile = profile;
        this.label = label;
        this.originalFilename = originalFilename;
        this.storageKey = storageKey;
        this.sizeBytes = sizeBytes;
        this.uploadedAt = Instant.now();
    }

    public Long getId() { return id; }
    public StudentProfile getProfile() { return profile; }
    public String getLabel() { return label; }
    public String getOriginalFilename() { return originalFilename; }
    public String getStorageKey() { return storageKey; }
    public long getSizeBytes() { return sizeBytes; }
    public Instant getUploadedAt() { return uploadedAt; }
    public String getExtractedText() { return extractedText; }
    public TextStatus getTextStatus() { return textStatus; }

    public void setExtraction(ResumeTextExtractor.Result result) {
        this.textStatus = result.status();
        this.extractedText = result.text();
    }
}
