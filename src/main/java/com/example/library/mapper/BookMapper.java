package com.example.library.mapper;

import com.example.library.dto.AddBookRequest;
import com.example.library.dto.BookResponse;
import com.example.library.entity.Book;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Maps between {@link Book} entities and their DTO representations.
 */
@Mapper(componentModel = "spring")
public interface BookMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "available", constant = "true")
    Book toEntity(AddBookRequest request);

    BookResponse toResponse(Book book);
}
