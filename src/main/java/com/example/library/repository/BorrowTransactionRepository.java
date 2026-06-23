package com.example.library.repository;

import com.example.library.entity.BorrowStatus;
import com.example.library.entity.BorrowTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BorrowTransactionRepository extends JpaRepository<BorrowTransaction, Long> {

    /**
     * Returns the open (currently-borrowed) transaction for a book, if any.
     * There can be at most one because a book has a single physical copy.
     */
    Optional<BorrowTransaction> findByBookIdAndStatus(Long bookId, BorrowStatus status);

    /**
     * Lists every transaction for a user filtered by status, newest first.
     * Used to print the books a user currently has borrowed.
     */
    List<BorrowTransaction> findByUserIdAndStatusOrderByBorrowDateDesc(Long userId, BorrowStatus status);
}
