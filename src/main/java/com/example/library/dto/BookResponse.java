package com.example.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Catalog view of a book.
 */
@Schema(description = "A book in the catalog")
public record BookResponse(
        Long id,
        String title,
        String author,
        String isbn,
        boolean available
) {
}
