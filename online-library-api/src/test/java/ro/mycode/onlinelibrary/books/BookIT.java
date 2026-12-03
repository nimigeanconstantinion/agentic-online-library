package ro.mycode.onlinelibrary.books;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlinelibrary.TestcontainersConfiguration;
import ro.mycode.onlinelibrary.authors.model.Author;
import ro.mycode.onlinelibrary.authors.repository.AuthorRepository;
import ro.mycode.onlinelibrary.books.model.Book;
import ro.mycode.onlinelibrary.books.repository.BookRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, BookIT.FixedClockConfig.class})
class BookIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private AuthorRepository authorRepository;

    private Author herbert;

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClockConfig {

        @Bean
        @Primary
        Clock fixedClock() {
            return BookFixtures.FIXED_CLOCK;
        }
    }

    @BeforeEach
    void setUp() {
        bookRepository.deleteAll();
        authorRepository.deleteAll();
        herbert = authorRepository.save(Author.builder().fullName("Frank Herbert").build());
    }

    private String duneJson() {
        return """
                {"isbn": "9780441172719", "title": "Dune", "publishedYear": 1965, "totalCopies": 3, "authorIds": [%d]}
                """.formatted(herbert.getId());
    }

    @Test
    void createPersistsBookAndLocationLeadsToIt() throws Exception {
        // Act
        String location = mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(duneJson()))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.availableCopies").value(3))
                .andExpect(jsonPath("$.authors[0].fullName").value("Frank Herbert"))
                .andExpect(jsonPath("$.createdAt").value("2026-01-15T10:00:00Z"))
                .andReturn().getResponse().getHeader("Location");

        // Assert
        mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isbn").value("9780441172719"))
                .andExpect(jsonPath("$.title").value("Dune"));
        Book saved = bookRepository.findAll().getFirst();
        assertThat(saved.getPublishedYear()).isEqualTo(1965);
        assertThat(saved.getTotalCopies()).isEqualTo(3);
        assertThat(saved.getCreatedAt()).isEqualTo(BookFixtures.CREATED_AT);
    }

    @Test
    void createReturns409OnDuplicateIsbnWithoutNewRow() throws Exception {
        // Arrange
        saveBook("9780441172719", "Dune", 1965);

        // Act + Assert
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(duneJson()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Book with ISBN '9780441172719' already exists"));
        assertThat(bookRepository.count()).isEqualTo(1);
    }

    @Test
    void createAllowsSameTitleWithDifferentIsbn() throws Exception {
        // Arrange
        saveBook("9780441013593", "Dune", 2005);

        // Act + Assert
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(duneJson()))
                .andExpect(status().isCreated());
        assertThat(bookRepository.count()).isEqualTo(2);
    }

    @Test
    void createReturns400WhenPublishedYearIsAfterClockYear() throws Exception {
        // Arrange
        String futureJson = """
                {"isbn": "9780441172719", "title": "Dune", "publishedYear": 2027, "totalCopies": 3, "authorIds": [%d]}
                """.formatted(herbert.getId());

        // Act + Assert
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(futureJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.publishedYear").value("must not be after the current year"));
        assertThat(bookRepository.count()).isZero();
    }

    @Test
    void searchReturnsBooksSortedByTitleByDefault() throws Exception {
        // Arrange
        saveBook("9780553293357", "Foundation", 1951);
        saveBook("9780441172719", "Dune", 1965);
        saveBook("9780547928227", "The Hobbit", 1937);

        // Act + Assert
        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].title").value("Dune"))
                .andExpect(jsonPath("$.content[1].title").value("Foundation"))
                .andExpect(jsonPath("$.content[2].title").value("The Hobbit"));
    }

    @Test
    void updateChangesBook() throws Exception {
        // Arrange
        Book book = saveBook("9780441172719", "Dune", 1965);
        String updateJson = """
                {"isbn": "9780441013593", "title": "Dune (40th Anniversary)", "publishedYear": 2005, "totalCopies": 5,
                 "authorIds": [%d]}
                """.formatted(herbert.getId());

        // Act
        mockMvc.perform(put("/api/books/" + book.getId()).contentType(MediaType.APPLICATION_JSON).content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune (40th Anniversary)"))
                .andExpect(jsonPath("$.availableCopies").value(5));

        // Assert
        Book updated = bookRepository.findById(book.getId()).orElseThrow();
        assertThat(updated.getIsbn()).isEqualTo("9780441013593");
        assertThat(updated.getPublishedYear()).isEqualTo(2005);
        assertThat(updated.getTotalCopies()).isEqualTo(5);
    }

    @Test
    void updateReturns409WhenIsbnBelongsToAnotherBook() throws Exception {
        // Arrange
        saveBook("9780441172719", "Dune", 1965);
        Book foundation = saveBook("9780553293357", "Foundation", 1951);

        // Act + Assert
        mockMvc.perform(put("/api/books/" + foundation.getId()).contentType(MediaType.APPLICATION_JSON).content(duneJson()))
                .andExpect(status().isConflict());
        assertThat(bookRepository.findById(foundation.getId()).orElseThrow().getIsbn()).isEqualTo("9780553293357");
    }

    @Test
    void deleteRemovesBookAndSecondDeleteReturns404() throws Exception {
        // Arrange
        Book book = saveBook("9780441172719", "Dune", 1965);

        // Act + Assert
        mockMvc.perform(delete("/api/books/" + book.getId()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/books/" + book.getId()))
                .andExpect(status().isNotFound());
        assertThat(bookRepository.count()).isZero();
    }

    private Book saveBook(String isbn, String title, int publishedYear) {
        return bookRepository.save(Book.builder()
                .isbn(isbn)
                .title(title)
                .publishedYear(publishedYear)
                .totalCopies(2)
                .createdAt(BookFixtures.CREATED_AT)
                .authors(new LinkedHashSet<>(Set.of(herbert)))
                .build());
    }
}
