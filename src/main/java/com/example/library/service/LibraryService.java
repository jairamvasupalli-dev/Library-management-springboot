package com.example.library.service;

import com.example.library.dto.AddBookRequest;
import com.example.library.dto.BookResponse;
import com.example.library.dto.BorrowedBookResponse;

import java.util.List;

/**
 * Use cases of the library: managing the catalog and the borrow/return lifecycle.
 */
public interface LibraryService {

    BookResponse addBook(AddBookRequest request);

    BookResponse borrowBook(Long bookId, Long userId);

    BookResponse returnBook(Long bookId, Long userId);

    List<BorrowedBookResponse> getBorrowedBooks(Long userId);
}
