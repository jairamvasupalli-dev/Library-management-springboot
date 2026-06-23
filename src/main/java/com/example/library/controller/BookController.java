package com.example.library.controller;

import com.example.library.dto.AddBookRequest;
import com.example.library.dto.BookResponse;
import com.example.library.dto.BorrowRequest;
import com.example.library.dto.ApiError;
import com.example.library.service.LibraryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

/**
 * Catalog and borrow/return endpoints for books.
 */
@RestController
@RequestMapping("/api/v1/books")
@RequiredArgsConstructor
@Tag(name = "Books", description = "Catalog management and borrowing")
public class BookController {

    private final LibraryService libraryService;

    @PostMapping
    @Operation(summary = "Add a new book to the catalog")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Book created"),
            @ApiResponse(responseCode = "400", description = "Invalid request",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "ISBN already exists",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<BookResponse> addBook(@Valid @RequestBody AddBookRequest request,
                                                 UriComponentsBuilder uriBuilder) {
        BookResponse created = libraryService.addBook(request);
        URI location = uriBuilder.path("/api/v1/books/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PostMapping("/{bookId}/borrow")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Borrow a book on behalf of a user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Book borrowed"),
            @ApiResponse(responseCode = "404", description = "Book or user not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Book is already borrowed",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public BookResponse borrowBook(@PathVariable Long bookId,
                                   @Valid @RequestBody BorrowRequest request) {
        return libraryService.borrowBook(bookId, request.userId());
    }

    @PostMapping("/{bookId}/return")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Return a previously borrowed book")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Book returned"),
            @ApiResponse(responseCode = "404", description = "Book or user not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Book is not borrowed by this user",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public BookResponse returnBook(@PathVariable Long bookId,
                                   @Valid @RequestBody BorrowRequest request) {
        return libraryService.returnBook(bookId, request.userId());
    }
}
