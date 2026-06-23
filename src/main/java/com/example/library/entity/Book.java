package com.example.library.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A book held in the library catalog.
 *
 * <p>{@code available} is a denormalized flag reflecting whether the single
 * physical copy is currently on the shelf. It is the source of truth guarded by
 * optimistic locking ({@link Version}) so two concurrent borrow attempts cannot
 * both succeed.
 */
@Entity
@Table(
        name = "books",
        indexes = {
                @Index(name = "idx_book_isbn", columnList = "isbn", unique = true),
                @Index(name = "idx_book_available", columnList = "available")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String author;

    @Column(nullable = false, unique = true, updatable = false)
    private String isbn;

    @Column(nullable = false)
    private boolean available;

    @Version
    private Long version;

    public void markBorrowed() {
        this.available = false;
    }

    public void markAvailable() {
        this.available = true;
    }
}
