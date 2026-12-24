package com.ehp.backend.documents.service.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

@Component
public class TesseractOcrService {
    private final boolean enabled;
    private final String executable;

    public TesseractOcrService(
            @Value("${documents.ocr.enabled:false}") boolean enabled,
            @Value("${documents.ocr.executable:tesseract}") String executable) {
        this.enabled = enabled;
        this.executable = executable;
    }

    public boolean isEnabled() { return enabled; }

    public String recognize(Path imagePath, Path privateDirectory) throws IOException {
        if (!enabled) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Local OCR is not enabled. Text extraction is available for text-based PDFs.");
        }
        Path output = Files.createTempFile(privateDirectory, "ocr-result-", ".txt");
        Process process = null;
        try {
            ProcessBuilder builder = new ProcessBuilder(executable, imagePath.toString(), "stdout", "-l", "eng");
            builder.redirectOutput(output.toFile());
            builder.redirectError(ProcessBuilder.Redirect.DISCARD);
            process = builder.start();
            if (!process.waitFor(15, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw unavailable();
            }
            if (process.exitValue() != 0 || Files.size(output) > 200_000) throw unavailable();
            return Files.readString(output);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw unavailable();
        } catch (IOException ex) {
            throw unavailable();
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
            Files.deleteIfExists(output);
        }
    }

    private ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Local OCR could not process this document. Check the local OCR installation and try again.");
    }
}
