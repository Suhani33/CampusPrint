package com.campusprint.controller;

import com.campusprint.exception.CampusPrintException;
import com.campusprint.exception.ResourceNotFoundException;
import com.campusprint.exception.UnauthorizedAccessException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UnauthorizedAccessException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String handleUnauthorized(UnauthorizedAccessException ex, Model model) {
        model.addAttribute("errorTitle", "Access Denied");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error/error";
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(ResourceNotFoundException ex, Model model) {
        model.addAttribute("errorTitle", "Not Found");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error/error";
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public String handleMaxUpload(MaxUploadSizeExceededException ex, Model model) {
        model.addAttribute("errorTitle", "File Too Large");
        model.addAttribute("errorMessage", "Uploaded file exceeds the maximum allowed size (25 MB per file / 100 MB total).");
        return "error/error";
    }

    @ExceptionHandler(CampusPrintException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handleDomainError(CampusPrintException ex, HttpServletRequest request, Model model) {
        model.addAttribute("errorTitle", "Request Could Not Be Completed");
        model.addAttribute("errorMessage", ex.getMessage());
        model.addAttribute("backUrl", request.getHeader("Referer"));
        return "error/error";
    }
}
