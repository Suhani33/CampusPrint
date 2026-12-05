package com.campusprint.service.document;

import org.springframework.web.multipart.MultipartFile;

/**
 * Abstraction for document validation and metadata/page extraction across file formats.
 */
public interface DocumentProcessor {
    boolean supports(String extension);
    DocumentMetadata extractMetadata(MultipartFile file);
}
