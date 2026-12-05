package com.campusprint.service.document;

import com.campusprint.exception.InvalidFileException;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Set;

@Component
public class ImageDocumentProcessor extends AbstractDocumentProcessor {

    private static final Set<String> SUPPORTED = Set.of("jpg", "jpeg", "png");

    @Override
    public boolean supports(String extension) {
        return extension != null && SUPPORTED.contains(extension.toLowerCase());
    }

    @Override
    public DocumentMetadata extractMetadata(MultipartFile file) {
        validateBaseFile(file);
        String ext = extractExtension(file.getOriginalFilename());
        try (InputStream is = file.getInputStream()) {
            BufferedImage img = ImageIO.read(is);
            if (img == null) {
                throw new InvalidFileException("Invalid image file: " + file.getOriginalFilename());
            }
        } catch (IOException ex) {
            throw new InvalidFileException("Could not inspect image: " + file.getOriginalFilename());
        }

        String contentType = "png".equals(ext) ? "image/png" : "image/jpeg";
        return new DocumentMetadata(
                file.getOriginalFilename(),
                ext,
                contentType,
                file.getSize(),
                1
        );
    }
}
