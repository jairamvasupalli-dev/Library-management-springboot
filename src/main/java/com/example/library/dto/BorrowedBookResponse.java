package com.example.library.dto;

import com.example.library.entity.BorrowStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * A single line of a user's borrowing record, flattening the transaction with
 * the book it refers to.
 */
@Schema(description = "A borrow record for a user")
public record BorrowedBookResponse(
        Long transactionId,
        Long bookId,
        String title,
        String author,
        String isbn,
        Instant borrowDate,
        Instant returnDate,
        BorrowStatus status
) {
}
