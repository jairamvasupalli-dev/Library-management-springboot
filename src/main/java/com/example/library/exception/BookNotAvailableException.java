package com.example.library.exception;

/**
 * Thrown when borrowing a book that is already on loan. Maps to HTTP 409.
 */
public class BookNotAvailableException extends RuntimeException {

    public BookNotAvailableException(Long bookId) {
        super("Book is not available for borrowing: id=" + bookId);
    }
}
