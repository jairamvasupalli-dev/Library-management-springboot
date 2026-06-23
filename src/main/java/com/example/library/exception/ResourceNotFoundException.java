package com.example.library.exception;

/**
 * Thrown when a referenced aggregate (book, user, transaction) does not exist.
 * Maps to HTTP 404.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public static ResourceNotFoundException book(Long id) {
        return new ResourceNotFoundException("Book not found: id=" + id);
    }

    public static ResourceNotFoundException user(Long id) {
        return new ResourceNotFoundException("User not found: id=" + id);
    }
}
