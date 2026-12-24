package com.ehp.backend.documents.service;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.http.HttpStatus;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;

@Component
public class DocumentFileValidator {
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};

    public ValidatedDocument validate(MultipartFile file, long maxBytes) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a non-empty medical document.");
        }
        if (file.getSize() > maxBytes) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "The document exceeds the 10 MB upload limit.");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || filename.isBlank() || filename.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The document filename is invalid.");
        }
        String safeName = filename.replace('\\', '/');
        safeName = safeName.substring(safeName.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "_");
        String extension = extension(safeName);
        byte[] content = file.getBytes();
        String type = detect(content);
        if (type == null || !matchesExtension(type, extension) || !matchesDeclaredType(type, file.getContentType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only valid PDF, JPG, JPEG, and PNG documents are supported.");
        }
        if (type.startsWith("image/")) {
            validateImage(content);
        } else {
            try (PDDocument pdf = Loader.loadPDF(content)) {
                if (pdf.getNumberOfPages() < 1 || pdf.getNumberOfPages() > 100) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The PDF page count is not supported.");
                }
            } catch (IOException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The PDF file is damaged or cannot be opened.");
            }
        }
        return new ValidatedDocument(safeName, type, extension, content);
    }

    private void validateImage(byte[] content) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            if (input == null) throw unsupported();
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw unsupported();
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels <= 0 || pixels > 40_000_000L) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The image dimensions are not supported.");
                }
            } finally {
                reader.dispose();
            }
        }
    }

    private String detect(byte[] data) {
        if (data.length >= 5 && data[0] == '%' && data[1] == 'P' && data[2] == 'D' && data[3] == 'F' && data[4] == '-') {
            return "application/pdf";
        }
        if (data.length >= 3 && (data[0] & 0xff) == 0xff && (data[1] & 0xff) == 0xd8 && (data[2] & 0xff) == 0xff) {
            return "image/jpeg";
        }
        if (data.length >= PNG_SIGNATURE.length) {
            for (int i = 0; i < PNG_SIGNATURE.length; i++) if (data[i] != PNG_SIGNATURE[i]) return null;
            return "image/png";
        }
        return null;
    }

    private boolean matchesExtension(String type, String extension) {
        return switch (type) {
            case "application/pdf" -> extension.equals(".pdf");
            case "image/jpeg" -> extension.equals(".jpg") || extension.equals(".jpeg");
            case "image/png" -> extension.equals(".png");
            default -> false;
        };
    }

    private boolean matchesDeclaredType(String detected, String declared) {
        if (declared == null || declared.isBlank() || declared.equalsIgnoreCase("application/octet-stream")) return true;
        return detected.equalsIgnoreCase(declared.split(";")[0].trim());
    }

    private String extension(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0) throw unsupported();
        String extension = name.substring(dot).toLowerCase(Locale.ROOT);
        if (!SetOfSupportedExtensions.contains(extension)) throw unsupported();
        return extension;
    }

    private ResponseStatusException unsupported() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only valid PDF, JPG, JPEG, and PNG documents are supported.");
    }

    private static final java.util.Set<String> SetOfSupportedExtensions = java.util.Set.of(".pdf", ".jpg", ".jpeg", ".png");

    public record ValidatedDocument(String originalFilename, String contentType, String extension, byte[] content) { }
}
