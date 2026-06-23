package com.example.library.mapper;

import com.example.library.dto.BorrowedBookResponse;
import com.example.library.entity.BorrowTransaction;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Flattens a {@link BorrowTransaction} (plus its book) into a borrow record DTO.
 */
@Mapper(componentModel = "spring")
public interface BorrowTransactionMapper {

    @Mapping(target = "transactionId", source = "id")
    @Mapping(target = "bookId", source = "book.id")
    @Mapping(target = "title", source = "book.title")
    @Mapping(target = "author", source = "book.author")
    @Mapping(target = "isbn", source = "book.isbn")
    BorrowedBookResponse toResponse(BorrowTransaction transaction);
}
