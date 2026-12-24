package com.ehp.backend.documents.service.impl;

import com.ehp.backend.documents.service.ExtractedPageText;
import com.ehp.backend.documents.service.MedicalDocumentTextExtractor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Component
public class PdfAndImageTextExtractor implements MedicalDocumentTextExtractor {
    private static final int MAX_PDF_PAGES = 30;
    private static final int MAX_EXTRACTED_CHARACTERS = 100_000;

    private final TesseractOcrService ocr;

    public PdfAndImageTextExtractor(TesseractOcrService ocr) {
        this.ocr = ocr;
    }

    @Override
    public List<ExtractedPageText> extract(Path path, String contentType) throws IOException {
        if ("application/pdf".equals(contentType)) return extractPdf(path);
        if (contentType.startsWith("image/")) return List.of(new ExtractedPageText(1, ocr.recognize(path, path.getParent())));
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This document type cannot be processed.");
    }

    private List<ExtractedPageText> extractPdf(Path path) throws IOException {
        List<ExtractedPageText> pages = new ArrayList<>();
        try (PDDocument pdf = Loader.loadPDF(path.toFile())) {
            if (pdf.isEncrypted()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password-protected PDFs are not supported.");
            if (pdf.getNumberOfPages() > MAX_PDF_PAGES) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PDF processing is limited to 30 pages.");
            PDFRenderer renderer = new PDFRenderer(pdf);
            int total = 0;
            int ocrPages = 0;
            for (int page = 1; page <= pdf.getNumberOfPages(); page++) {
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String text = stripper.getText(pdf).strip();
                if (text.isBlank() && ocr.isEnabled()) {
                    if (++ocrPages > 5) {
                        throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                                "Local OCR is limited to five scanned PDF pages per request.");
                    }
                    Path rendered = Files.createTempFile(path.getParent(), "ocr-page-", ".png");
                    try {
                        BufferedImage image = renderer.renderImageWithDPI(page - 1, 150);
                        ImageIO.write(image, "png", rendered.toFile());
                        text = ocr.recognize(rendered, path.getParent()).strip();
                    } finally {
                        Files.deleteIfExists(rendered);
                    }
                }
                total += text.length();
                if (total > MAX_EXTRACTED_CHARACTERS) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "The extracted document text exceeds the processing limit.");
                if (!text.isBlank()) pages.add(new ExtractedPageText(page, text));
            }
        }
        if (pages.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    ocr.isEnabled()
                            ? "No readable text was found. Review the document image quality and try again."
                            : "No embedded text was found. Enable local OCR to process scanned PDFs.");
        }
        return pages;
    }
}
