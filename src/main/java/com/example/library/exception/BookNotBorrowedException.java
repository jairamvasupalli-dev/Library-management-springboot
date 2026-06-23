package com.example.library.exception;

/**
 * Thrown when returning a book that has no open borrow transaction, or when the
 * returning user is not the current borrower. Maps to HTTP 409.
 */
public class BookNotBorrowedException extends RuntimeException {

    public BookNotBorrowedException(String message) {
        super(message);
    }
}
