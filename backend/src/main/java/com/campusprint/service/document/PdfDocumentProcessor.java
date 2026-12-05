package com.campusprint.service.document;

import com.campusprint.exception.InvalidFileException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Component
public class PdfDocumentProcessor extends AbstractDocumentProcessor {

    @Override
    public boolean supports(String extension) {
        return "pdf".equalsIgnoreCase(extension);
    }

    @Override
    public DocumentMetadata extractMetadata(MultipartFile file) {
        validateBaseFile(file);
        try (PDDocument doc = Loader.loadPDF(file.getBytes())) {
            int pages = Math.max(1, doc.getNumberOfPages());
            return new DocumentMetadata(
                    file.getOriginalFilename(),
                    "pdf",
                    "application/pdf",
                    file.getSize(),
                    pages
            );
        } catch (IOException ex) {
            throw new InvalidFileException("Unable to read PDF document: " + file.getOriginalFilename());
        }
    }
}
