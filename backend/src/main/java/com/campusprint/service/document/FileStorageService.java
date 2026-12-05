package com.campusprint.service.document;

import com.campusprint.config.AppProperties;
import com.campusprint.exception.InvalidFileException;
import com.campusprint.exception.ResourceNotFoundException;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

/**
 * Coordinates polymorphic DocumentProcessor dispatch and secure UUID file storage outside static web root.
 */
@Service
public class FileStorageService {

    private final List<DocumentProcessor> processors;
    private final Path uploadRoot;

    public FileStorageService(List<DocumentProcessor> processors, AppProperties appProperties) {
        this.processors = processors;
        this.uploadRoot = Paths.get(appProperties.getStorage().getUploadDir()).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(uploadRoot);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not initialize upload directory: " + uploadRoot, ex);
        }
    }

    public DocumentMetadata inspectFile(MultipartFile file) {
        if (file == null || file.getOriginalFilename() == null) {
            throw new InvalidFileException("File is missing.");
        }
        String original = Paths.get(file.getOriginalFilename()).getFileName().toString();
        int dot = original.lastIndexOf('.');
        if (dot < 0 || dot == original.length() - 1) {
            throw new InvalidFileException("Unsupported file without extension: " + original);
        }
        String ext = original.substring(dot + 1).toLowerCase();

        DocumentProcessor processor = processors.stream()
                .filter(p -> p.supports(ext))
                .findFirst()
                .orElseThrow(() -> new InvalidFileException(
                        "Unsupported file type '." + ext + "'. Allowed: PDF, DOC, DOCX, PPT, PPTX, JPG, JPEG, PNG."));

        return processor.extractMetadata(file);
    }

    public String store(MultipartFile file, String extension) {
        String storedFilename = UUID.randomUUID() + "." + extension.toLowerCase();
        Path target = uploadRoot.resolve(storedFilename).normalize();
        if (!target.startsWith(uploadRoot)) {
            throw new InvalidFileException("Unsafe file storage path.");
        }
        try {
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return storedFilename;
        } catch (IOException ex) {
            throw new InvalidFileException("Failed to store uploaded file.");
        }
    }

    public Resource loadAsResource(String storedFilename) {
        try {
            Path filePath = uploadRoot.resolve(storedFilename).normalize();
            if (!filePath.startsWith(uploadRoot) || !Files.exists(filePath)) {
                throw new ResourceNotFoundException("Document file not found.");
            }
            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResourceNotFoundException("Document file is not readable.");
            }
            return resource;
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("Invalid document path.");
        }
    }
}
