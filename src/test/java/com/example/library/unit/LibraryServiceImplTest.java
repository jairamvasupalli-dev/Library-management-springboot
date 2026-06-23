package com.example.library.unit;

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
import com.example.library.service.LibraryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("LibraryServiceImpl")
class LibraryServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-06-24T10:15:30Z");

    @Mock private BookRepository bookRepository;
    @Mock private UserRepository userRepository;
    @Mock private BorrowTransactionRepository transactionRepository;
    @Mock private BookMapper bookMapper;
    @Mock private BorrowTransactionMapper transactionMapper;

    private LibraryServiceImpl service;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
        service = new LibraryServiceImpl(
                bookRepository, userRepository, transactionRepository,
                bookMapper, transactionMapper, fixedClock);
    }

    private Book bookWith(Long id, boolean available) {
        return Book.builder()
                .id(id).title("Clean Code").author("Martin")
                .isbn("9780132350884").available(available).build();
    }

    private User userWith(Long id) {
        return User.builder().id(id).name("Alice").build();
    }

    @Nested
    @DisplayName("addBook")
    class AddBook {

        @Test
        @DisplayName("persists a new book and returns its response")
        void addsBook() {
            AddBookRequest request = new AddBookRequest("Clean Code", "Martin", "9780132350884");
            Book entity = bookWith(null, true);
            Book saved = bookWith(1L, true);
            BookResponse response = new BookResponse(1L, "Clean Code", "Martin", "9780132350884", true);

            when(bookRepository.existsByIsbn("9780132350884")).thenReturn(false);
            when(bookMapper.toEntity(request)).thenReturn(entity);
            when(bookRepository.save(entity)).thenReturn(saved);
            when(bookMapper.toResponse(saved)).thenReturn(response);

            assertThat(service.addBook(request)).isEqualTo(response);
        }

        @Test
        @DisplayName("rejects a duplicate ISBN")
        void rejectsDuplicateIsbn() {
            AddBookRequest request = new AddBookRequest("Clean Code", "Martin", "9780132350884");
            when(bookRepository.existsByIsbn("9780132350884")).thenReturn(true);

            assertThatThrownBy(() -> service.addBook(request))
                    .isInstanceOf(DuplicateIsbnException.class);
            verify(bookRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("borrowBook")
    class BorrowBook {

        @Test
        @DisplayName("marks the book unavailable and records a transaction")
        void borrowsAvailableBook() {
            Book book = bookWith(1L, true);
            when(userRepository.findById(10L)).thenReturn(Optional.of(userWith(10L)));
            when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
            when(bookMapper.toResponse(book))
                    .thenReturn(new BookResponse(1L, "Clean Code", "Martin", "9780132350884", false));

            BookResponse response = service.borrowBook(1L, 10L);

            assertThat(response.available()).isFalse();
            assertThat(book.isAvailable()).isFalse();

            ArgumentCaptor<BorrowTransaction> captor = ArgumentCaptor.forClass(BorrowTransaction.class);
            verify(transactionRepository).save(captor.capture());
            BorrowTransaction tx = captor.getValue();
            assertThat(tx.getStatus()).isEqualTo(BorrowStatus.BORROWED);
            assertThat(tx.getBorrowDate()).isEqualTo(NOW);
            assertThat(tx.getUser().getId()).isEqualTo(10L);
        }

        @Test
        @DisplayName("fails when the user does not exist")
        void failsForUnknownUser() {
            when(userRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.borrowBook(1L, 99L))
                    .isInstanceOf(ResourceNotFoundException.class);
            verify(bookRepository, never()).findById(any());
        }

        @Test
        @DisplayName("fails when the book does not exist")
        void failsForUnknownBook() {
            when(userRepository.findById(10L)).thenReturn(Optional.of(userWith(10L)));
            when(bookRepository.findById(7L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.borrowBook(7L, 10L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Book not found");
            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("fails when the book is already borrowed")
        void failsWhenUnavailable() {
            when(userRepository.findById(10L)).thenReturn(Optional.of(userWith(10L)));
            when(bookRepository.findById(1L)).thenReturn(Optional.of(bookWith(1L, false)));

            assertThatThrownBy(() -> service.borrowBook(1L, 10L))
                    .isInstanceOf(BookNotAvailableException.class);
            verify(transactionRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("returnBook")
    class ReturnBook {

        @Test
        @DisplayName("closes the open transaction and frees the book")
        void returnsBorrowedBook() {
            Book book = bookWith(1L, false);
            User user = userWith(10L);
            BorrowTransaction tx = BorrowTransaction.builder()
                    .id(5L).user(user).book(book)
                    .borrowDate(NOW.minusSeconds(3600))
                    .status(BorrowStatus.BORROWED).build();

            when(userRepository.existsById(10L)).thenReturn(true);
            when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
            when(transactionRepository.findByBookIdAndStatus(1L, BorrowStatus.BORROWED))
                    .thenReturn(Optional.of(tx));
            when(bookMapper.toResponse(book))
                    .thenReturn(new BookResponse(1L, "Clean Code", "Martin", "9780132350884", true));

            BookResponse response = service.returnBook(1L, 10L);

            assertThat(response.available()).isTrue();
            assertThat(book.isAvailable()).isTrue();
            assertThat(tx.getStatus()).isEqualTo(BorrowStatus.RETURNED);
            assertThat(tx.getReturnDate()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("fails when the user does not exist")
        void failsForUnknownUser() {
            when(userRepository.existsById(99L)).thenReturn(false);

            assertThatThrownBy(() -> service.returnBook(1L, 99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("User not found");
            verify(bookRepository, never()).findById(any());
        }

        @Test
        @DisplayName("fails when the book does not exist")
        void failsForUnknownBook() {
            when(userRepository.existsById(10L)).thenReturn(true);
            when(bookRepository.findById(7L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.returnBook(7L, 10L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Book not found");
            verify(transactionRepository, never()).findByBookIdAndStatus(any(), any());
        }

        @Test
        @DisplayName("fails when the book is not currently borrowed")
        void failsWhenNotBorrowed() {
            when(userRepository.existsById(10L)).thenReturn(true);
            when(bookRepository.findById(1L)).thenReturn(Optional.of(bookWith(1L, true)));
            when(transactionRepository.findByBookIdAndStatus(1L, BorrowStatus.BORROWED))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.returnBook(1L, 10L))
                    .isInstanceOf(BookNotBorrowedException.class);
        }

        @Test
        @DisplayName("fails when a different user tries to return the book")
        void failsForWrongUser() {
            Book book = bookWith(1L, false);
            BorrowTransaction tx = BorrowTransaction.builder()
                    .id(5L).user(userWith(10L)).book(book)
                    .borrowDate(NOW).status(BorrowStatus.BORROWED).build();

            when(userRepository.existsById(20L)).thenReturn(true);
            when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
            when(transactionRepository.findByBookIdAndStatus(1L, BorrowStatus.BORROWED))
                    .thenReturn(Optional.of(tx));

            assertThatThrownBy(() -> service.returnBook(1L, 20L))
                    .isInstanceOf(BookNotBorrowedException.class);
            assertThat(book.isAvailable()).isFalse();
        }
    }

    @Nested
    @DisplayName("getBorrowedBooks")
    class GetBorrowedBooks {

        @Test
        @DisplayName("returns the user's open borrow records")
        void listsBorrowedBooks() {
            BorrowedBookResponse record = new BorrowedBookResponse(
                    5L, 1L, "Clean Code", "Martin", "9780132350884", NOW, null, BorrowStatus.BORROWED);
            BorrowTransaction tx = BorrowTransaction.builder().id(5L).build();

            when(userRepository.existsById(10L)).thenReturn(true);
            when(transactionRepository.findByUserIdAndStatusOrderByBorrowDateDesc(10L, BorrowStatus.BORROWED))
                    .thenReturn(List.of(tx));
            when(transactionMapper.toResponse(tx)).thenReturn(record);

            assertThat(service.getBorrowedBooks(10L)).containsExactly(record);
        }

        @Test
        @DisplayName("fails when the user does not exist")
        void failsForUnknownUser() {
            when(userRepository.existsById(99L)).thenReturn(false);

            assertThatThrownBy(() -> service.getBorrowedBooks(99L))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }
}
