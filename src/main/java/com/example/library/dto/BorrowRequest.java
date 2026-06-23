package com.example.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Request payload identifying the member performing a borrow or return.
 */
@Schema(description = "Identifies the member borrowing/returning a book")
public record BorrowRequest(

        @Schema(example = "1")
        @NotNull(message = "userId is required")
        @Positive(message = "userId must be positive")
        Long userId
) {
}
