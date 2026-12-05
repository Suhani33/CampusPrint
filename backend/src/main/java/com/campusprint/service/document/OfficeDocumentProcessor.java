package com.campusprint.service.document;

import com.campusprint.exception.InvalidFileException;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Set;

@Component
public class OfficeDocumentProcessor extends AbstractDocumentProcessor {

    private static final Set<String> SUPPORTED = Set.of("doc", "docx", "ppt", "pptx");

    @Override
    public boolean supports(String extension) {
        return extension != null && SUPPORTED.contains(extension.toLowerCase());
    }

    @Override
    public DocumentMetadata extractMetadata(MultipartFile file) {
        validateBaseFile(file);
        String ext = extractExtension(file.getOriginalFilename());
        int pages = 1;

        try (InputStream is = file.getInputStream()) {
            if ("pptx".equals(ext)) {
                try (XMLSlideShow ppt = new XMLSlideShow(is)) {
                    pages = Math.max(1, ppt.getSlides().size());
                }
            } else if ("docx".equals(ext)) {
                try (XWPFDocument docx = new XWPFDocument(is)) {
                    int docPages = docx.getProperties().getExtendedProperties().getUnderlyingProperties().getPages();
                    int paragraphs = docx.getParagraphs().size();
                    pages = docPages > 0 ? docPages : Math.max(1, (int) Math.ceil(paragraphs / 25.0));
                }
            }
        } catch (IOException | RuntimeException ex) {
            throw new InvalidFileException("Invalid or corrupted Office file: " + file.getOriginalFilename());
        }

        String contentType = file.getContentType() != null ? file.getContentType() : "application/octet-stream";
        return new DocumentMetadata(
                file.getOriginalFilename(),
                ext,
                contentType,
                file.getSize(),
                pages
        );
    }
}
