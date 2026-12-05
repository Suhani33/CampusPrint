package com.campusprint.exception;

/**
 * Base runtime exception for CampusPrint domain errors.
 */
public class CampusPrintException extends RuntimeException {
    public CampusPrintException(String message) {
        super(message);
    }

    public CampusPrintException(String message, Throwable cause) {
        super(message, cause);
    }
}
