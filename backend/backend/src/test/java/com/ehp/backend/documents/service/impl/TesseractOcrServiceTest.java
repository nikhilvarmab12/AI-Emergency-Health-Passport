package com.ehp.backend.documents.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TesseractOcrServiceTest {
    @TempDir Path tempDirectory;

    @Test
    void disabledOcrReturnsUnavailableWithoutLaunchingAProcess() {
        var service = new TesseractOcrService(false, "tesseract");

        var error = assertThrows(ResponseStatusException.class,
                () -> service.recognize(tempDirectory.resolve("synthetic.png"), tempDirectory));

        assertEquals(503, error.getStatusCode().value());
    }

    @Test
    void missingLocalOcrExecutableFailsWithASafeMessage() throws Exception {
        Path image = tempDirectory.resolve("synthetic.png");
        Files.write(image, new byte[]{1, 2, 3});
        var service = new TesseractOcrService(true, tempDirectory.resolve("missing-tesseract").toString());

        var error = assertThrows(ResponseStatusException.class,
                () -> service.recognize(image, tempDirectory));

        assertEquals(503, error.getStatusCode().value());
        assertEquals("Local OCR could not process this document. Check the local OCR installation and try again.",
                error.getReason());
    }
}
