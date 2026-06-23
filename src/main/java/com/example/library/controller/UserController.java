package com.example.library.controller;

import com.example.library.dto.BorrowedBookResponse;
import com.example.library.service.LibraryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Read endpoints scoped to a library member.
 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "Member borrowing records")
public class UserController {

    private final LibraryService libraryService;

    @GetMapping("/{userId}/borrowed-books")
    @Operation(summary = "List all books currently borrowed by a user")
    public List<BorrowedBookResponse> getBorrowedBooks(@PathVariable Long userId) {
        return libraryService.getBorrowedBooks(userId);
    }
}
