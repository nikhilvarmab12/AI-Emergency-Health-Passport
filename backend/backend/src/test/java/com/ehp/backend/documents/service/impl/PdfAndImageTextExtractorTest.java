package com.ehp.backend.documents.service.impl;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfAndImageTextExtractorTest {
    @TempDir Path tempDirectory;

    @Test
    void extractsPdfTextAndPreservesItsPageNumber() throws Exception {
        Path pdfPath = tempDirectory.resolve("synthetic.pdf");
        try (PDDocument pdf = new PDDocument()) {
            PDPage page = new PDPage();
            pdf.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(pdf, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700);
                content.showText("Allergy: Synthetic allergy");
                content.endText();
            }
            pdf.save(pdfPath.toFile());
        }

        var pages = new PdfAndImageTextExtractor(new TesseractOcrService(false, "tesseract"))
                .extract(pdfPath, "application/pdf");

        assertEquals(1, pages.size());
        assertEquals(1, pages.get(0).pageNumber());
        assertTrue(pages.get(0).text().contains("Allergy: Synthetic allergy"));
    }

    @Test
    void extractsExpectedFactsFromSyntheticTwoColumnMedicalPdf() throws Exception {
        Path pdfPath = tempDirectory.resolve("synthetic-medical-report.pdf");
        try (PDDocument pdf = new PDDocument()) {
            PDPage page = new PDPage();
            pdf.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(pdf, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.setLeading(16);
                content.newLineAtOffset(50, 700);
                for (String line : List.of(
                        "Patient Name", "Synthetic Patient",
                        "Blood Group", "O positive (O+)",
                        "Known Allergy", "Synthetic allergy",
                        "Test Name", "Hemoglobin",
                        "Lab Value", "12.5",
                        "Unit", "g/dL",
                        "Reference Range", "12-16")) {
                    content.showText(line);
                    content.newLine();
                }
                content.endText();
            }
            pdf.save(pdfPath.toFile());
        }

        var textExtractor = new PdfAndImageTextExtractor(new TesseractOcrService(false, "tesseract"));
        var pages = textExtractor.extract(pdfPath, "application/pdf");
        var facts = new RuleBasedExplicitLabelMedicalFactExtractor().extract(pages);

        assertEquals(4, facts.size());
        assertEquals("Synthetic Patient", facts.get(0).value());
        assertEquals("O+", facts.get(1).value());
        assertEquals(1, facts.get(1).sourcePage());
        assertTrue(facts.get(1).sourceText().contains("Blood Group\nO positive (O+)"));
        assertEquals("Synthetic allergy", facts.get(2).value());
        var lab = facts.get(3);
        assertEquals("Hemoglobin", lab.value());
        assertEquals("12.5", lab.labValue());
        assertEquals("g/dL", lab.unit());
        assertEquals("12-16", lab.referenceRange());
        assertTrue(lab.sourceText().contains("Test Name\nHemoglobin"));
    }

    @Test
    void scannedPdfFailsClearlyWhenOptionalOcrIsDisabled() throws Exception {
        Path pdfPath = tempDirectory.resolve("blank.pdf");
        try (PDDocument pdf = new PDDocument()) {
            pdf.addPage(new PDPage());
            pdf.save(pdfPath.toFile());
        }

        var error = assertThrows(ResponseStatusException.class,
                () -> new PdfAndImageTextExtractor(new TesseractOcrService(false, "tesseract"))
                        .extract(pdfPath, "application/pdf"));

        assertEquals(503, error.getStatusCode().value());
    }
}
