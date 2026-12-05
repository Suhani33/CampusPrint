package com.campusprint.service.document;

import com.campusprint.exception.InvalidFileException;
import org.springframework.web.multipart.MultipartFile;

/**
 * Abstract base class providing shared file size, extension, and safety validation.
 */
public abstract class AbstractDocumentProcessor implements DocumentProcessor {

    protected static final long MAX_FILE_SIZE_BYTES = 25L * 1024L * 1024L;

    protected void validateBaseFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("Uploaded file cannot be empty.");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new InvalidFileException("File exceeds maximum allowed size of 25 MB.");
        }
        String name = file.getOriginalFilename();
        if (name == null || name.isBlank() || name.contains("..")) {
            throw new InvalidFileException("Invalid file name.");
        }
    }

    protected String extractExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0 || idx == filename.length() - 1) {
            throw new InvalidFileException("File must have a valid extension.");
        }
        return filename.substring(idx + 1).toLowerCase();
    }
}
