package com.ehp.backend.documents.service;

import com.ehp.backend.documents.service.DocumentFileValidator.ValidatedDocument;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DocumentFileValidatorTest {
    private final DocumentFileValidator validator = new DocumentFileValidator();

    @Test
    void acceptsStructurallyValidPdf() throws Exception {
        byte[] pdfBytes;
        try (PDDocument pdf = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            pdf.addPage(new PDPage());
            pdf.save(output);
            pdfBytes = output.toByteArray();
        }

        ValidatedDocument result = validator.validate(
                new MockMultipartFile("file", "report.pdf", "application/pdf", pdfBytes), 1024 * 1024);

        assertEquals("application/pdf", result.contentType());
        assertEquals("report.pdf", result.originalFilename());
    }

    @Test
    void rejectsPdfHeaderWithInvalidPdfContents() {
        assertThrows(ResponseStatusException.class, () -> validator.validate(
                new MockMultipartFile("file", "report.pdf", "application/pdf", "%PDF-not-a-pdf".getBytes()), 1024));
    }

    @Test
    void rejectsUnsupportedFileAndOversizedFile() {
        assertThrows(ResponseStatusException.class, () -> validator.validate(
                new MockMultipartFile("file", "report.txt", "text/plain", "allergies: none".getBytes()), 1024));
        assertThrows(ResponseStatusException.class, () -> validator.validate(
                new MockMultipartFile("file", "report.pdf", "application/pdf", new byte[12]), 10));
    }

    @Test
    void checksImageContentAgainstTheClaimedTypeAndExtension() throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        var result = validator.validate(new MockMultipartFile("file", "scan.png", "image/png", output.toByteArray()), 1024);
        assertEquals("image/png", result.contentType());
        assertThrows(ResponseStatusException.class, () -> validator.validate(
                new MockMultipartFile("file", "scan.pdf", "application/pdf", output.toByteArray()), 1024));
    }
}
