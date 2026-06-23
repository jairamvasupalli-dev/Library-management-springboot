package com.example.library.service;

import com.example.library.dto.AddBookRequest;
import com.example.library.dto.BookResponse;
import com.example.library.dto.BorrowedBookResponse;
import com.example.library.entity.Book;
import com.example.library.entity.BorrowStatus;
import com.example.library.entity.BorrowTransaction;
import com.example.library.entity.User;
import com.example.library.exception.BookNotAvailableException;
import com.example.library.exception.BookNotBorrowedException;
import com.example.library.exception.DuplicateIsbnException;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.mapper.BookMapper;
import com.example.library.mapper.BorrowTransactionMapper;
import com.example.library.repository.BookRepository;
import com.example.library.repository.BorrowTransactionRepository;
import com.example.library.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Default {@link LibraryService} implementation.
 *
 * <p>Business rules enforced here:
 * <ul>
 *   <li>ISBNs are unique across the catalog.</li>
 *   <li>A book has a single physical copy, so it can be borrowed by at most one
 *       user at a time (guarded by the {@code available} flag plus optimistic
 *       locking on {@link Book}).</li>
 *   <li>A book can only be returned by the member who currently holds it.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LibraryServiceImpl implements LibraryService {

    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final BorrowTransactionRepository transactionRepository;
    private final BookMapper bookMapper;
    private final BorrowTransactionMapper transactionMapper;
    private final Clock clock;

    @Override
    @Transactional
    public BookResponse addBook(AddBookRequest request) {
        if (bookRepository.existsByIsbn(request.isbn())) {
            throw new DuplicateIsbnException(request.isbn());
        }
        Book saved = bookRepository.save(bookMapper.toEntity(request));
        log.info("Added book id={} isbn={}", saved.getId(), saved.getIsbn());
        return bookMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public BookResponse borrowBook(Long bookId, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ResourceNotFoundException.user(userId));
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> ResourceNotFoundException.book(bookId));

        if (!book.isAvailable()) {
            throw new BookNotAvailableException(bookId);
        }

        book.markBorrowed();

        BorrowTransaction tx = BorrowTransaction.builder()
                .user(user)
                .book(book)
                .borrowDate(Instant.now(clock))
                .status(BorrowStatus.BORROWED)
                .build();
        transactionRepository.save(tx);

        log.info("User id={} borrowed book id={}", userId, bookId);
        return bookMapper.toResponse(book);
    }

    @Override
    @Transactional
    public BookResponse returnBook(Long bookId, Long userId) {
        if (!userRepository.existsById(userId)) {
            throw ResourceNotFoundException.user(userId);
        }
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> ResourceNotFoundException.book(bookId));

        BorrowTransaction tx = transactionRepository
                .findByBookIdAndStatus(bookId, BorrowStatus.BORROWED)
                .orElseThrow(() -> new BookNotBorrowedException(
                        "Book is not currently borrowed: id=" + bookId));

        if (!tx.getUser().getId().equals(userId)) {
            throw new BookNotBorrowedException(
                    "Book id=" + bookId + " was not borrowed by user id=" + userId);
        }

        tx.markReturned(Instant.now(clock));
        book.markAvailable();

        log.info("User id={} returned book id={}", userId, bookId);
        return bookMapper.toResponse(book);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BorrowedBookResponse> getBorrowedBooks(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw ResourceNotFoundException.user(userId);
        }
        return transactionRepository
                .findByUserIdAndStatusOrderByBorrowDateDesc(userId, BorrowStatus.BORROWED)
                .stream()
                .map(transactionMapper::toResponse)
                .toList();
    }
}
