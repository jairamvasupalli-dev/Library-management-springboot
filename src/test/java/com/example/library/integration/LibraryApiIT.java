package com.example.library.integration;

import com.example.library.dto.AddBookRequest;
import com.example.library.dto.BorrowRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests over the real Spring context, JPA, and an in-memory H2.
 * Members id=1 and id=2 are seeded via data.sql.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Library API (integration)")
class LibraryApiIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private long addBook(String title, String author, String isbn) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddBookRequest(title, author, isbn))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.available", is(true)))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void borrow(long bookId, long userId) throws Exception {
        mockMvc.perform(post("/api/v1/books/{id}/borrow", bookId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BorrowRequest(userId))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("full borrow then return lifecycle")
    void borrowAndReturnLifecycle() throws Exception {
        long bookId = addBook("Domain-Driven Design", "Evans", "9780321125217");

        borrow(bookId, 1L);

        mockMvc.perform(get("/api/v1/users/{id}/borrowed-books", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].bookId", is((int) bookId)))
                .andExpect(jsonPath("$[0].status", is("BORROWED")));

        mockMvc.perform(post("/api/v1/books/{id}/return", bookId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BorrowRequest(1L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available", is(true)));

        mockMvc.perform(get("/api/v1/users/{id}/borrowed-books", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @DisplayName("borrowing an already-borrowed book returns 409")
    void cannotBorrowTwice() throws Exception {
        long bookId = addBook("Refactoring", "Fowler", "9780201485677");
        borrow(bookId, 1L);

        mockMvc.perform(post("/api/v1/books/{id}/borrow", bookId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BorrowRequest(2L))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)));
    }

    @Test
    @DisplayName("adding a duplicate ISBN returns 409")
    void duplicateIsbnRejected() throws Exception {
        addBook("Effective Java", "Bloch", "9780134685991");

        mockMvc.perform(post("/api/v1/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AddBookRequest("Effective Java 3e", "Bloch", "9780134685991"))))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("invalid request body returns 400 with field details")
    void validationError() throws Exception {
        mockMvc.perform(post("/api/v1/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AddBookRequest("", "Author", "not-an-isbn"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.details", hasSize(2)));
    }

    @Test
    @DisplayName("borrowing for an unknown user returns 404")
    void unknownUserReturns404() throws Exception {
        long bookId = addBook("The Pragmatic Programmer", "Hunt", "9780135957059");

        mockMvc.perform(post("/api/v1/books/{id}/borrow", bookId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BorrowRequest(999L))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("returning a book held by another user returns 409")
    void wrongUserReturnRejected() throws Exception {
        long bookId = addBook("Patterns of Enterprise Application Architecture", "Fowler", "9780321127426");
        borrow(bookId, 1L);

        mockMvc.perform(post("/api/v1/books/{id}/return", bookId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BorrowRequest(2L))))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("returning a book that is not borrowed returns 409")
    void returnNotBorrowedRejected() throws Exception {
        long bookId = addBook("Working Effectively with Legacy Code", "Feathers", "9780131177055");

        mockMvc.perform(post("/api/v1/books/{id}/return", bookId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BorrowRequest(1L))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("not currently borrowed")));
    }

    @Test
    @DisplayName("borrowing an unknown book returns 404")
    void unknownBookReturns404() throws Exception {
        mockMvc.perform(post("/api/v1/books/{id}/borrow", 999_999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BorrowRequest(1L))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("listing borrowed books for an unknown user returns 404")
    void unknownUserListReturns404() throws Exception {
        mockMvc.perform(get("/api/v1/users/{id}/borrowed-books", 999_999L))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("malformed JSON body returns 400")
    void malformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/api/v1/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ not valid json "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Malformed JSON")));
    }
}
