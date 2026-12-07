package ro.mycode.onlinelibrary.books.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlinelibrary.authors.exceptions.AuthorNotFoundException;
import ro.mycode.onlinelibrary.books.BookFixtures;
import ro.mycode.onlinelibrary.books.dto.BookRequest;
import ro.mycode.onlinelibrary.books.dto.BookSearchRequest;
import ro.mycode.onlinelibrary.books.exceptions.BookAlreadyExistsException;
import ro.mycode.onlinelibrary.books.exceptions.BookNotFoundException;
import ro.mycode.onlinelibrary.books.service.BookCommandService;
import ro.mycode.onlinelibrary.books.service.BookQueryService;
import ro.mycode.onlinelibrary.system.PageResponse;

@WebMvcTest(BookController.class)
@Import(BookControllerTest.FixedClockConfig.class)
class BookControllerTest {

    private static final String DUNE_JSON = """
            {"isbn": "9780441172719", "title": "Dune", "publishedYear": 1965, "totalCopies": 3, "authorIds": [1]}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookQueryService bookQueryService;

    @MockitoBean
    private BookCommandService bookCommandService;

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClockConfig {

        @Bean
        Clock clock() {
            return BookFixtures.FIXED_CLOCK;
        }
    }

    @Test
    void searchReturns200WithPageOfBooks() throws Exception {
        // Arrange
        when(bookQueryService.search(new BookSearchRequest(null, null, 0, 12, "title", "asc")))
                .thenReturn(new PageResponse<>(List.of(BookFixtures.duneResponse(1L)), 0, 12, 1, 1));

        // Act + Assert
        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].isbn").value("9780441172719"))
                .andExpect(jsonPath("$.content[0].availableCopies").value(3))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-01-15T10:00:00Z"))
                .andExpect(jsonPath("$.content[0].authors[0].fullName").value("Frank Herbert"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void searchPassesQueryParametersToService() throws Exception {
        // Arrange
        BookSearchRequest expected = new BookSearchRequest(3L, "dune", 2, 5, "publishedYear", "desc");
        when(bookQueryService.search(expected)).thenReturn(new PageResponse<>(List.of(), 2, 5, 11, 3));

        // Act + Assert
        mockMvc.perform(get("/api/books")
                        .param("authorId", "3").param("search", "dune").param("page", "2").param("size", "5")
                        .param("sort", "publishedYear").param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(11))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void searchReturns400WhenParametersAreOutOfRange() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/books").param("size", "51").param("page", "-1")
                        .param("sort", "isbn").param("direction", "up"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors.size").exists())
                .andExpect(jsonPath("$.errors.page").exists())
                .andExpect(jsonPath("$.errors.sort").value("must be one of: title, publishedYear, createdAt"))
                .andExpect(jsonPath("$.errors.direction").value("must be one of: asc, desc"));
        verifyNoInteractions(bookQueryService);
    }

    @Test
    void searchReturns400WhenSizeIsNotANumber() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/books").param("size", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").value("Invalid value 'abc'"));
        verifyNoInteractions(bookQueryService);
    }

    @Test
    void createReturns400WhenAuthorIdsAreEmptyOrMissing() throws Exception {
        // Arrange
        String emptyAuthorsJson = """
                {"isbn": "9780441172719", "title": "Dune", "publishedYear": 1965, "totalCopies": 3, "authorIds": []}
                """;
        String missingAuthorsJson = """
                {"isbn": "9780441172719", "title": "Dune", "publishedYear": 1965, "totalCopies": 3}
                """;

        // Act + Assert
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(emptyAuthorsJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.authorIds").exists());
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(missingAuthorsJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.authorIds").exists());
        verifyNoInteractions(bookCommandService);
    }

    @Test
    void createAndUpdateReturn400WhenAuthorIdsContainDuplicates() throws Exception {
        // Arrange
        String duplicatesJson = """
                {"isbn": "9780441172719", "title": "Dune", "publishedYear": 1965, "totalCopies": 3, "authorIds": [1, 1]}
                """;

        // Act + Assert
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(duplicatesJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors.authorIds").exists());
        mockMvc.perform(put("/api/books/1").contentType(MediaType.APPLICATION_JSON).content(duplicatesJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.authorIds").exists());
        verifyNoInteractions(bookCommandService);
    }

    @Test
    void createReturns404WhenAnAuthorDoesNotExist() throws Exception {
        // Arrange
        when(bookCommandService.create(any(BookRequest.class))).thenThrow(new AuthorNotFoundException(1L));

        // Act + Assert
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(DUNE_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Author with id 1 was not found"));
    }

    @Test
    void updateReturns404WhenAnAuthorDoesNotExist() throws Exception {
        // Arrange
        when(bookCommandService.update(eq(1L), any(BookRequest.class))).thenThrow(new AuthorNotFoundException(1L));

        // Act + Assert
        mockMvc.perform(put("/api/books/1").contentType(MediaType.APPLICATION_JSON).content(DUNE_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Author with id 1 was not found"));
    }

    @Test
    void findByIdReturns200WhenBookExists() throws Exception {
        // Arrange
        when(bookQueryService.findById(1L)).thenReturn(BookFixtures.duneResponse(1L));

        // Act + Assert
        mockMvc.perform(get("/api/books/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.publishedYear").value(1965))
                .andExpect(jsonPath("$.totalCopies").value(3));
    }

    @Test
    void findByIdReturns404WhenBookDoesNotExist() throws Exception {
        // Arrange
        when(bookQueryService.findById(99L)).thenThrow(new BookNotFoundException(99L));

        // Act + Assert
        mockMvc.perform(get("/api/books/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Book with id 99 was not found"));
    }

    @Test
    void findByIdReturns400WhenIdIsNotANumber() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/books/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").value("Invalid value 'abc'"));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        // Arrange
        when(bookCommandService.create(BookFixtures.duneRequest())).thenReturn(BookFixtures.duneResponse(1L));

        // Act + Assert
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(DUNE_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/books/1"))
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void createReturns409WhenIsbnIsTaken() throws Exception {
        // Arrange
        when(bookCommandService.create(any(BookRequest.class)))
                .thenThrow(new BookAlreadyExistsException("9780441172719"));

        // Act + Assert
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(DUNE_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Book with ISBN '9780441172719' already exists"));
    }

    @Test
    void createReturns400WithFieldErrorsWhenRequestIsInvalid() throws Exception {
        // Arrange
        String invalidJson = """
                {"isbn": "123", "title": "", "publishedYear": 1200, "totalCopies": 0}
                """;

        // Act + Assert
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors.isbn").value("must have exactly 13 digits"))
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.publishedYear").exists())
                .andExpect(jsonPath("$.errors.totalCopies").exists());
        verifyNoInteractions(bookCommandService);
    }

    @Test
    void createReturns400WhenPublishedYearIsInTheFuture() throws Exception {
        // Arrange
        String futureJson = """
                {"isbn": "9780441172719", "title": "Dune", "publishedYear": 2027, "totalCopies": 3, "authorIds": [1]}
                """;

        // Act + Assert
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(futureJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.publishedYear").value("must not be after the current year"));
        verifyNoInteractions(bookCommandService);
    }

    @Test
    void createAcceptsCurrentYear() throws Exception {
        // Arrange
        String currentYearJson = """
                {"isbn": "9780441172719", "title": "Dune", "publishedYear": 2026, "totalCopies": 3, "authorIds": [1]}
                """;
        when(bookCommandService.create(any(BookRequest.class))).thenReturn(BookFixtures.duneResponse(1L));

        // Act + Assert
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(currentYearJson))
                .andExpect(status().isCreated());
    }

    @Test
    void createReturns500WithoutExceptionMessageWhenSomethingUnexpectedFails() throws Exception {
        // Arrange
        when(bookCommandService.create(any(BookRequest.class))).thenThrow(new IllegalStateException("db exploded"));

        // Act + Assert
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(DUNE_JSON))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Unexpected server error"));
    }

    @Test
    void updateReturns200WithUpdatedBook() throws Exception {
        // Arrange
        when(bookCommandService.update(eq(1L), any(BookRequest.class))).thenReturn(BookFixtures.duneResponse(1L));

        // Act + Assert
        mockMvc.perform(put("/api/books/1").contentType(MediaType.APPLICATION_JSON).content(DUNE_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune"));
    }

    @Test
    void updateReturns404WhenBookDoesNotExist() throws Exception {
        // Arrange
        when(bookCommandService.update(eq(99L), any(BookRequest.class))).thenThrow(new BookNotFoundException(99L));

        // Act + Assert
        mockMvc.perform(put("/api/books/99").contentType(MediaType.APPLICATION_JSON).content(DUNE_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Book with id 99 was not found"));
    }

    @Test
    void updateReturns409WhenIsbnBelongsToAnotherBook() throws Exception {
        // Arrange
        when(bookCommandService.update(eq(2L), any(BookRequest.class)))
                .thenThrow(new BookAlreadyExistsException("9780441172719"));

        // Act + Assert
        mockMvc.perform(put("/api/books/2").contentType(MediaType.APPLICATION_JSON).content(DUNE_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Book with ISBN '9780441172719' already exists"));
    }

    @Test
    void updateReturns400WhenRequestIsInvalid() throws Exception {
        // Arrange
        String invalidJson = """
                {"isbn": "97804411727190", "title": "Dune", "totalCopies": 3}
                """;

        // Act + Assert
        mockMvc.perform(put("/api/books/1").contentType(MediaType.APPLICATION_JSON).content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.isbn").value("must have exactly 13 digits"))
                .andExpect(jsonPath("$.errors.publishedYear").exists());
        verifyNoInteractions(bookCommandService);
    }

    @Test
    void deleteReturns204() throws Exception {
        // Act + Assert
        mockMvc.perform(delete("/api/books/1"))
                .andExpect(status().isNoContent());
        verify(bookCommandService).delete(1L);
    }

    @Test
    void deleteReturns404WhenBookDoesNotExist() throws Exception {
        // Arrange
        doThrow(new BookNotFoundException(99L)).when(bookCommandService).delete(99L);

        // Act + Assert
        mockMvc.perform(delete("/api/books/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Book with id 99 was not found"));
    }
}
