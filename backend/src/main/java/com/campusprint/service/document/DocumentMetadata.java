package com.campusprint.service.document;

public record DocumentMetadata(
        String originalFilename,
        String extension,
        String contentType,
        long sizeBytes,
        int detectedPages
) {
}
