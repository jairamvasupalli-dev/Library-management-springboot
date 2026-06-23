package com.example.library.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * An immutable-ish ledger entry recording a single borrow/return cycle of a
 * {@link Book} by a {@link User}.
 *
 * <p>One row is created when a book is borrowed; the same row is closed (status
 * flipped to {@code RETURNED}, {@code returnDate} stamped) when it is returned.
 */
@Entity
@Table(
        name = "borrow_transactions",
        indexes = {
                @Index(name = "idx_tx_user", columnList = "user_id"),
                @Index(name = "idx_tx_book", columnList = "book_id"),
                @Index(name = "idx_tx_book_status", columnList = "book_id,status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BorrowTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(nullable = false, updatable = false)
    private Instant borrowDate;

    @Column
    private Instant returnDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private BorrowStatus status;

    public void markReturned(Instant when) {
        this.returnDate = when;
        this.status = BorrowStatus.RETURNED;
    }
}
