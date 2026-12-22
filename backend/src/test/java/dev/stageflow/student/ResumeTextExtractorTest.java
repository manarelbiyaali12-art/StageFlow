package dev.stageflow.student;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.util.List;

import dev.stageflow.demo.DemoPdfAccess;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;

class ResumeTextExtractorTest {

    private final ResumeTextExtractor extractor = new ResumeTextExtractor();

    @Test
    void extractsTheTextLayerOfARealPdf() {
        byte[] pdf = DemoPdfAccess.demoPdf("Test Student", "Backend developer", "UIR", "Engineering degree", "Rabat",
                List.of("Java", "Spring Boot", "Docker", "MySQL"));
        ResumeTextExtractor.Result r = extractor.extract(pdf);
        assertThat(r.status()).isEqualTo(Resume.TextStatus.EXTRACTED);
        assertThat(r.text()).contains("Backend developer").contains("Spring Boot").contains("FICTIONAL");
    }

    @Test
    void aPdfWithoutTextLayerIsEmptyLikeAScannedCv() throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage());
            doc.save(out);
            assertThat(extractor.extract(out.toByteArray()).status()).isEqualTo(Resume.TextStatus.EMPTY);
        }
    }

    @Test
    void anUnreadableFileFailsWithoutThrowing() {
        ResumeTextExtractor.Result r = extractor.extract("%PDF-1.4 not really a pdf".getBytes());
        assertThat(r.status()).isEqualTo(Resume.TextStatus.FAILED);
        assertThat(r.text()).isNull();
    }
}
