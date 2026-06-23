package com.example.library.exception;

/**
 * Thrown when adding a book whose ISBN already exists in the catalog.
 * Maps to HTTP 409.
 */
public class DuplicateIsbnException extends RuntimeException {

    public DuplicateIsbnException(String isbn) {
        super("A book with ISBN '" + isbn + "' already exists");
    }
}
