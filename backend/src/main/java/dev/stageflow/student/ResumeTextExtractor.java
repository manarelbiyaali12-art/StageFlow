package dev.stageflow.student;

import java.io.IOException;

import dev.stageflow.student.Resume.TextStatus;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Extracts plain text from an uploaded PDF with Apache PDFBox (local; the file never leaves the server).
 * Limits keep a hostile or huge PDF from costing too much: input is already capped at 5 MB by {@link FileStorageService},
 * only the first 6 pages are read and the text is truncated to 60 000 characters.
 * A scanned (image-only) PDF has no text layer: status EMPTY. ResumeService may invoke authenticated private OCR after scanning.
 */
@Component
public class ResumeTextExtractor {

    private static final Logger log = LoggerFactory.getLogger(ResumeTextExtractor.class);
    static final int MAX_PAGES = 6;
    static final int MAX_CHARS = 60_000;

    public record Result(TextStatus status, String text) { }

    public Result extract(byte[] pdf) {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(1);
            stripper.setEndPage(MAX_PAGES);
            String text = stripper.getText(doc).replace('\u0000', ' ').strip();
            if (text.length() > MAX_CHARS) text = text.substring(0, MAX_CHARS);
            return text.isBlank() ? new Result(TextStatus.EMPTY, null) : new Result(TextStatus.EXTRACTED, text);
        } catch (IOException | RuntimeException e) {
            // Encrypted, corrupted or exotic PDFs: the file stays usable for applications, Smart Match just ignores its text.
            log.info("Resume text extraction failed: {}", e.getClass().getSimpleName());
            return new Result(TextStatus.FAILED, null);
        }
    }
}
