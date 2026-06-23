package com.example.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Request payload for adding a book to the catalog.
 */
@Schema(description = "Details required to add a new book")
public record AddBookRequest(

        @Schema(example = "Clean Architecture")
        @NotBlank(message = "title is required")
        String title,

        @Schema(example = "Robert C. Martin")
        @NotBlank(message = "author is required")
        String author,

        @Schema(example = "9780134494166", description = "10 or 13 digit ISBN")
        @NotBlank(message = "isbn is required")
        @Pattern(regexp = "\\d{10}|\\d{13}", message = "isbn must be 10 or 13 digits")
        String isbn
) {
}
