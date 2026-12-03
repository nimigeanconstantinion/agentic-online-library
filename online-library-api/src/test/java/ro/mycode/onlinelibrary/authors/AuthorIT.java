package ro.mycode.onlinelibrary.authors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlinelibrary.TestcontainersConfiguration;
import ro.mycode.onlinelibrary.authors.model.Author;
import ro.mycode.onlinelibrary.authors.repository.AuthorRepository;
import ro.mycode.onlinelibrary.books.BookFixtures;
import ro.mycode.onlinelibrary.books.model.Book;
import ro.mycode.onlinelibrary.books.repository.BookRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthorIT {

    private static final String HERBERT_JSON = """
            {"fullName": "Frank Herbert"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthorRepository authorRepository;

    @Autowired
    private BookRepository bookRepository;

    @BeforeEach
    void setUp() {
        bookRepository.deleteAll();
        authorRepository.deleteAll();
    }

    @Test
    void createPersistsAuthorAndLocationLeadsToIt() throws Exception {
        // Act
        String location = mockMvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON).content(HERBERT_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.fullName").value("Frank Herbert"))
                .andReturn().getResponse().getHeader("Location");

        // Assert
        mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Frank Herbert"));
        assertThat(authorRepository.findAll()).extracting(Author::getFullName).containsExactly("Frank Herbert");
    }

    @Test
    void createReturns409OnDuplicateNameWithoutNewRow() throws Exception {
        // Arrange
        saveAuthor("Frank Herbert");

        // Act + Assert
        mockMvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON).content(HERBERT_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Author with name 'Frank Herbert' already exists"));
        assertThat(authorRepository.count()).isEqualTo(1);
    }

    @Test
    void createReturns400WhenNameIsBlank() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON).content("{\"fullName\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").exists());
        assertThat(authorRepository.count()).isZero();
    }

    @Test
    void findAllReturnsAuthorsSortedByName() throws Exception {
        // Arrange
        saveAuthor("Isaac Asimov");
        saveAuthor("Frank Herbert");
        saveAuthor("J. R. R. Tolkien");

        // Act + Assert
        mockMvc.perform(get("/api/authors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].fullName").value("Frank Herbert"))
                .andExpect(jsonPath("$[1].fullName").value("Isaac Asimov"))
                .andExpect(jsonPath("$[2].fullName").value("J. R. R. Tolkien"));
    }

    @Test
    void findByIdReturns404WhenAuthorDoesNotExist() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/authors/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Author with id 999999 was not found"));
    }

    @Test
    void updateChangesAuthor() throws Exception {
        // Arrange
        Author author = saveAuthor("Frank Herbert");

        // Act
        mockMvc.perform(put("/api/authors/" + author.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\": \"Franklin Patrick Herbert\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Franklin Patrick Herbert"));

        // Assert
        assertThat(authorRepository.findById(author.getId()).orElseThrow().getFullName())
                .isEqualTo("Franklin Patrick Herbert");
    }

    @Test
    void updateReturns409WhenNameBelongsToAnotherAuthor() throws Exception {
        // Arrange
        saveAuthor("Frank Herbert");
        Author asimov = saveAuthor("Isaac Asimov");

        // Act + Assert
        mockMvc.perform(put("/api/authors/" + asimov.getId()).contentType(MediaType.APPLICATION_JSON).content(HERBERT_JSON))
                .andExpect(status().isConflict());
        assertThat(authorRepository.findById(asimov.getId()).orElseThrow().getFullName()).isEqualTo("Isaac Asimov");
    }

    @Test
    void deleteRemovesAuthorAndSecondDeleteReturns404() throws Exception {
        // Arrange
        Author author = saveAuthor("Frank Herbert");

        // Act + Assert
        mockMvc.perform(delete("/api/authors/" + author.getId()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/authors/" + author.getId()))
                .andExpect(status().isNotFound());
        assertThat(authorRepository.count()).isZero();
    }

    @Test
    void deleteReturns409WhenAuthorHasBooksAndKeepsAuthor() throws Exception {
        // Arrange
        Author author = saveAuthor("Frank Herbert");
        bookRepository.save(Book.builder()
                .isbn(BookFixtures.DUNE_ISBN)
                .title("Dune")
                .publishedYear(1965)
                .totalCopies(3)
                .createdAt(BookFixtures.CREATED_AT)
                .authors(new LinkedHashSet<>(Set.of(author)))
                .build());

        // Act + Assert
        mockMvc.perform(delete("/api/authors/" + author.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Author with id " + author.getId() + " has books and cannot be deleted"));
        assertThat(authorRepository.count()).isEqualTo(1);
    }

    private Author saveAuthor(String fullName) {
        return authorRepository.save(Author.builder().fullName(fullName).build());
    }
}
